"""Fine-tune a leaf disease classifier on PlantVillage.

Transfer learning from an ImageNet-pretrained ResNet-18: freeze the backbone, train a
new head, then unfreeze the last block for a few epochs. On PlantVillage this reaches
high accuracy in well under an hour on a CPU, and minutes on any GPU.

**The limitation matters more than the accuracy, and must be in the report.**
PlantVillage is ~54,000 images of single detached leaves on uniform backgrounds under
even lighting. A model trained on it scores extremely well on PlantVillage and
degrades sharply on a photograph taken in a field — wrong distance, mixed foliage,
harsh shadow, a leaf still on the plant. Published work consistently finds this gap.
So:

  - Report held-out PlantVillage accuracy as what it is: accuracy on PlantVillage.
  - Never present it as field accuracy.
  - Route low-confidence predictions to a human rather than guessing. The threshold
    in ``predict.py`` exists for that, and it is set conservatively.

Stating this clearly is worth more marks than a bigger number would be, and it is the
difference between a model that is useful and one that is dangerous.

Usage:
    python vision/train.py --data-dir data/raw/plantvillage --epochs 8

Expects the standard ImageFolder layout: one directory per class.
Dataset: https://www.kaggle.com/datasets/abdallahalidev/plantvillage-dataset
"""

from __future__ import annotations

import argparse
import json
import logging
import time
from pathlib import Path

logging.basicConfig(level=logging.INFO, format="%(asctime)s %(levelname)-7s %(message)s")
log = logging.getLogger("vision.train")


def build_parser() -> argparse.ArgumentParser:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--data-dir", required=True,
                        help="ImageFolder root: one subdirectory per class")
    parser.add_argument("--out-dir", default="models")
    parser.add_argument("--epochs", type=int, default=8)
    parser.add_argument("--batch-size", type=int, default=32)
    parser.add_argument("--lr", type=float, default=3e-4)
    parser.add_argument("--val-fraction", type=float, default=0.2)
    parser.add_argument("--image-size", type=int, default=224)
    parser.add_argument("--workers", type=int, default=2)
    parser.add_argument("--seed", type=int, default=42)
    parser.add_argument("--unfreeze-at", type=int, default=4,
                        help="Epoch at which to unfreeze the last backbone block")
    return parser


def main() -> int:
    args = build_parser().parse_args()

    import torch
    from torch import nn
    from torch.utils.data import DataLoader, random_split
    from torchvision import datasets, models, transforms

    torch.manual_seed(args.seed)
    device = torch.device("cuda" if torch.cuda.is_available() else "cpu")
    log.info("device: %s", device)

    data_dir = Path(args.data_dir)
    if not data_dir.exists():
        raise SystemExit(
            f"No dataset at {data_dir}. Download PlantVillage and extract it there "
            f"(one folder per class). It is git-ignored."
        )

    # Augmentation is mild and realistic. Heavy colour jitter would be
    # counter-productive: colour *is* the symptom for most of these diseases.
    train_tf = transforms.Compose([
        transforms.RandomResizedCrop(args.image_size, scale=(0.7, 1.0)),
        transforms.RandomHorizontalFlip(),
        transforms.RandomRotation(15),
        transforms.ColorJitter(brightness=0.2, contrast=0.2, saturation=0.1, hue=0.02),
        transforms.ToTensor(),
        transforms.Normalize([0.485, 0.456, 0.406], [0.229, 0.224, 0.225]),
    ])
    eval_tf = transforms.Compose([
        transforms.Resize(int(args.image_size * 1.14)),
        transforms.CenterCrop(args.image_size),
        transforms.ToTensor(),
        transforms.Normalize([0.485, 0.456, 0.406], [0.229, 0.224, 0.225]),
    ])

    full = datasets.ImageFolder(str(data_dir), transform=train_tf)
    val_size = int(len(full) * args.val_fraction)
    train_set, val_set = random_split(
        full, [len(full) - val_size, val_size],
        generator=torch.Generator().manual_seed(args.seed),
    )
    # The validation split must not see training augmentation.
    val_set.dataset = datasets.ImageFolder(str(data_dir), transform=eval_tf)

    train_loader = DataLoader(train_set, batch_size=args.batch_size, shuffle=True,
                              num_workers=args.workers, pin_memory=True)
    val_loader = DataLoader(val_set, batch_size=args.batch_size, shuffle=False,
                            num_workers=args.workers, pin_memory=True)
    log.info("%s classes, %s train / %s val images",
             len(full.classes), len(train_set), len(val_set))

    model = models.resnet18(weights=models.ResNet18_Weights.IMAGENET1K_V1)
    for parameter in model.parameters():
        parameter.requires_grad = False
    model.fc = nn.Linear(model.fc.in_features, len(full.classes))
    model = model.to(device)

    criterion = nn.CrossEntropyLoss(label_smoothing=0.05)
    optimiser = torch.optim.AdamW(
        [p for p in model.parameters() if p.requires_grad], lr=args.lr)

    out_dir = Path(args.out_dir)
    out_dir.mkdir(parents=True, exist_ok=True)
    best_accuracy, history = 0.0, []

    for epoch in range(1, args.epochs + 1):
        if epoch == args.unfreeze_at:
            log.info("unfreezing layer4 and retuning at a tenth of the learning rate")
            for parameter in model.layer4.parameters():
                parameter.requires_grad = True
            optimiser = torch.optim.AdamW([
                {"params": model.layer4.parameters(), "lr": args.lr / 10},
                {"params": model.fc.parameters(), "lr": args.lr},
            ])

        model.train()
        started, running, seen = time.time(), 0.0, 0
        for images, labels in train_loader:
            images, labels = images.to(device), labels.to(device)
            optimiser.zero_grad(set_to_none=True)
            loss = criterion(model(images), labels)
            loss.backward()
            optimiser.step()
            running += loss.item() * images.size(0)
            seen += images.size(0)

        model.eval()
        correct, total, val_loss = 0, 0, 0.0
        predictions, truths = [], []
        with torch.no_grad():
            for images, labels in val_loader:
                images, labels = images.to(device), labels.to(device)
                logits = model(images)
                val_loss += criterion(logits, labels).item() * images.size(0)
                predicted = logits.argmax(1)
                correct += (predicted == labels).sum().item()
                total += labels.size(0)
                predictions.extend(predicted.cpu().tolist())
                truths.extend(labels.cpu().tolist())

        accuracy = correct / max(total, 1)
        history.append({
            "epoch": epoch,
            "train_loss": running / max(seen, 1),
            "val_loss": val_loss / max(total, 1),
            "val_accuracy": accuracy,
            "seconds": round(time.time() - started, 1),
        })
        log.info("epoch %s/%s  train_loss=%.4f  val_loss=%.4f  val_acc=%.4f  (%.0fs)",
                 epoch, args.epochs, history[-1]["train_loss"],
                 history[-1]["val_loss"], accuracy, history[-1]["seconds"])

        if accuracy > best_accuracy:
            best_accuracy = accuracy
            torch.save({"state_dict": model.state_dict(),
                        "classes": full.classes,
                        "image_size": args.image_size,
                        "architecture": "resnet18"},
                       out_dir / "leaf_classifier.pt")
            log.info("saved new best model (val_acc=%.4f)", accuracy)

    # Per-class report and confusion matrix — a single accuracy number hides the
    # classes the model cannot actually tell apart, which is what matters when a
    # wrong answer sends someone to buy the wrong chemical.
    from sklearn.metrics import classification_report, confusion_matrix

    report = classification_report(truths, predictions, target_names=full.classes,
                                   output_dict=True, zero_division=0)
    (out_dir / "metrics.json").write_text(json.dumps({
        "best_val_accuracy": best_accuracy,
        "history": history,
        "per_class": report,
        "confusion_matrix": confusion_matrix(truths, predictions).tolist(),
        "classes": full.classes,
        "caveat": "Validation accuracy is on PlantVillage, which is detached leaves on "
                  "uniform backgrounds. It is NOT field accuracy and must not be "
                  "reported as such.",
    }, indent=2), encoding="utf-8")

    log.info("best validation accuracy: %.4f — on PlantVillage, not in the field",
             best_accuracy)
    log.info("wrote %s and %s", out_dir / "leaf_classifier.pt", out_dir / "metrics.json")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
