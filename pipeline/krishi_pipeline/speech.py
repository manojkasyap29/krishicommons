"""Indic speech and translation, through Bhashini.

Voice is not a nice-to-have on this platform, it is the access condition. Typing
Kannada or Malayalam on a phone keyboard is a wall; speaking is not. The people who
hold the deepest knowledge are the least likely to type, and the frontend already
records audio for the oral archive — this gives that audio a transcript.

Bhashini is the Indian government's national language mission: free registration,
covers the 22 scheduled languages, and is the politically and practically sensible
dependency for a platform about Indian agriculture. The browser's own speech engine
already handles live dictation in the composer, with nothing sent anywhere; this is
for recorded files, where the browser cannot help.

Without ``BHASHINI_USER_ID`` and ``BHASHINI_API_KEY`` every function here raises
rather than silently degrading: a transcript that quietly did not happen is worse
than an error, because the archive requires one to publish.
"""

from __future__ import annotations

import base64
import logging
import os
from dataclasses import dataclass
from pathlib import Path

import requests
from tenacity import (retry, retry_if_not_exception_type, stop_after_attempt,
                      wait_exponential)

log = logging.getLogger(__name__)

CONFIG_URL = "https://meity-auth.ulcacontrib.org/ulca/apis/v0/model/getModelsPipeline"
PIPELINE_ID = "64392f96daac500b55c543cd"  # MeitY's public inference pipeline

# The languages the platform already seeds content in.
SUPPORTED = {
    "hi": "Hindi", "kn": "Kannada", "ml": "Malayalam", "mr": "Marathi",
    "ta": "Tamil", "te": "Telugu", "bn": "Bengali", "gu": "Gujarati",
    "pa": "Punjabi", "or": "Odia", "as": "Assamese", "en": "English",
}


class SpeechUnavailable(RuntimeError):
    pass


def _credentials() -> tuple[str, str]:
    user_id = os.getenv("BHASHINI_USER_ID")
    api_key = os.getenv("BHASHINI_API_KEY")
    if not (user_id and api_key):
        raise SpeechUnavailable(
            "BHASHINI_USER_ID and BHASHINI_API_KEY are not set. Register free at "
            "bhashini.gov.in. Live dictation in the composer uses the browser's own "
            "engine and needs no key; this is only for recorded audio files."
        )
    return user_id, api_key


@dataclass
class Pipeline:
    endpoint: str
    auth_header: str
    auth_value: str
    service_id: str


@retry(stop=stop_after_attempt(3), wait=wait_exponential(multiplier=2, min=2, max=20),
       retry=retry_if_not_exception_type(SpeechUnavailable))
def _configure(task: str, source: str, target: str | None = None) -> Pipeline:
    """Ask Bhashini which model and endpoint to use for this task and language pair.

    Bhashini is a broker: the model behind a language pair changes, so the service id
    is looked up per call rather than hard-coded.
    """
    user_id, api_key = _credentials()
    language = {"sourceLanguage": source}
    if target:
        language["targetLanguage"] = target

    response = requests.post(
        CONFIG_URL,
        headers={"userID": user_id, "ulcaApiKey": api_key},
        json={"pipelineTasks": [{"taskType": task, "config": {"language": language}}],
              "pipelineRequestConfig": {"pipelineId": PIPELINE_ID}},
        timeout=60,
    )
    response.raise_for_status()
    payload = response.json()

    config = payload["pipelineResponseConfig"][0]["config"][0]
    inference = payload["pipelineInferenceAPIEndPoint"]
    return Pipeline(
        endpoint=inference["callbackUrl"],
        auth_header=inference["inferenceApiKey"]["name"],
        auth_value=inference["inferenceApiKey"]["value"],
        service_id=config["serviceId"],
    )


@retry(stop=stop_after_attempt(3), wait=wait_exponential(multiplier=2, min=2, max=30),
       retry=retry_if_not_exception_type(SpeechUnavailable))
def transcribe(audio_path: str | Path, language: str) -> str:
    """Speech to text. Returns the transcript in the language spoken.

    Not translated: the archive stores the transcript in the language actually spoken
    and keeps translation as a separate, separately-reviewed record, because a
    translation is an interpretation and the platform treats it as one.
    """
    _credentials()  # fail fast and legibly before any network call
    if language not in SUPPORTED:
        raise SpeechUnavailable(
            f"Language {language!r} is not in the supported set: {sorted(SUPPORTED)}")

    pipeline = _configure("asr", language)
    audio = base64.b64encode(Path(audio_path).read_bytes()).decode("ascii")

    response = requests.post(
        pipeline.endpoint,
        headers={pipeline.auth_header: pipeline.auth_value},
        json={
            "pipelineTasks": [{
                "taskType": "asr",
                "config": {
                    "language": {"sourceLanguage": language},
                    "serviceId": pipeline.service_id,
                    "audioFormat": Path(audio_path).suffix.lstrip(".") or "wav",
                    "samplingRate": 16000,
                },
            }],
            "inputData": {"audio": [{"audioContent": audio}]},
        },
        timeout=300,
    )
    response.raise_for_status()
    outputs = response.json()["pipelineResponse"][0]["output"]
    return " ".join(item.get("source", "") for item in outputs).strip()


@retry(stop=stop_after_attempt(3), wait=wait_exponential(multiplier=2, min=2, max=30),
       retry=retry_if_not_exception_type(SpeechUnavailable))
def translate(text: str, source: str, target: str = "en") -> str:
    """Machine translation, for a bilingual volunteer to review.

    Never published as-is. The platform already models a translation as its own
    reviewable record with a translator and a reviewer, and already refuses to let a
    translator approve their own work. A machine draft enters that same workflow as
    the draft — which is the only arrangement that means anything when nobody on the
    team reads the language.
    """
    _credentials()
    pipeline = _configure("translation", source, target)
    response = requests.post(
        pipeline.endpoint,
        headers={pipeline.auth_header: pipeline.auth_value},
        json={
            "pipelineTasks": [{
                "taskType": "translation",
                "config": {
                    "language": {"sourceLanguage": source, "targetLanguage": target},
                    "serviceId": pipeline.service_id,
                },
            }],
            "inputData": {"input": [{"source": text}]},
        },
        timeout=180,
    )
    response.raise_for_status()
    outputs = response.json()["pipelineResponse"][0]["output"]
    return " ".join(item.get("target", "") for item in outputs).strip()


def available() -> bool:
    try:
        _credentials()
        return True
    except SpeechUnavailable:
        return False
