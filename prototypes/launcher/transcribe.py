import json
import sys
import wave

from vosk import KaldiRecognizer, Model, SetLogLevel


def transcribe(model_path, audio_path):
    SetLogLevel(-1)
    model = Model(model_path)
    with wave.open(audio_path, "rb") as audio:
        recognizer = KaldiRecognizer(model, audio.getframerate())
        segments = []
        while chunk := audio.readframes(4000):
            if recognizer.AcceptWaveform(chunk):
                segments.append(json.loads(recognizer.Result())["text"])
        segments.append(json.loads(recognizer.FinalResult())["text"])
    return " ".join(filter(None, segments))


if __name__ == "__main__":
    print(transcribe(sys.argv[1], sys.argv[2]))
