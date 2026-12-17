"""Classify one leaf image, and know when to refuse.

The refusal is the point. A classifier trained on PlantVillage is confident and often
wrong on a real field photograph, so anything below the confidence floor is returned
as "uncertain" and routed to a human instead of being dressed up as a diagnosis.
The floor is deliberately high: a false "healthy" on a spreading infection, or a
confident wrong disease that sends someone to buy the wrong chemical, costs a season.
"""

from __future__ import annotations

import argparse
import json
from pathlib import Path

# Below this top-class probability, say so rather than answer.
CONFIDENCE_FLOOR = 0.70
# If the top two classes are this close, the model is not distinguishing them.
MARGIN_FLOOR = 0.15

DEFAULT_MODEL = Path("models/leaf_classifier.pt")


def load(model_path: Path = DEFAULT_MODEL):
    import torch
    from torch import nn
    from torchvision import models

    if not model_path.exists():
        raise SystemExit(f"No model at {model_path}. Train one with vision/train.py.")

    checkpoint = torch.load(model_path, map_location="cpu")
    model = models.resnet18()
    model.fc = nn.Linear(model.fc.in_features, len(checkpoint["classes"]))
    model.load_state_dict(checkpoint["state_dict"])
    model.eval()
    return model, checkpoint["classes"], checkpoint.get("image_size", 224)


def predict(image_path: Path, model_path: Path = DEFAULT_MODEL) -> dict:
    import torch
    from PIL import Image
    from torchvision import transforms

    model, classes, image_size = load(model_path)
    transform = transforms.Compose([
        transforms.Resize(int(image_size * 1.14)),
        transforms.CenterCrop(image_size),
        transforms.ToTensor(),
        transforms.Normalize([0.485, 0.456, 0.406], [0.229, 0.224, 0.225]),
    ])

    tensor = transform(Image.open(image_path).convert("RGB")).unsqueeze(0)
    with torch.no_grad():
        probabilities = torch.softmax(model(tensor)[0], dim=0)

    top = torch.topk(probabilities, k=min(3, len(classes)))
    ranked = [{"label": classes[i], "probability": round(float(p), 4)}
              for p, i in zip(top.values.tolist(), top.indices.tolist())]

    confident = (
        ranked[0]["probability"] >= CONFIDENCE_FLOOR
        and (len(ranked) < 2
             or ranked[0]["probability"] - ranked[1]["probability"] >= MARGIN_FLOOR)
    )

    return {
        "predictions": ranked,
        "confident": confident,
        "verdict": ranked[0]["label"] if confident else "uncertain",
        "advice": (
            "Treat this as a suggestion to check, not a diagnosis. Confirm with your "
            "KVK or agriculture officer before applying anything."
            if confident else
            "The model cannot tell confidently from this photograph. Post it on the "
            "platform with the crop and district so a person can look at it."
        ),
        "caveat": "Trained on PlantVillage (detached leaves, plain backgrounds). "
                  "Accuracy on field photographs is materially lower.",
    }


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("image")
    parser.add_argument("--model", default=str(DEFAULT_MODEL))
    args = parser.parse_args()
    print(json.dumps(predict(Path(args.image), Path(args.model)), indent=2))
