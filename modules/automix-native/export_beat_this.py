import argparse
import hashlib
import json
import os

import numpy as np
import onnx
import onnxruntime as ort
import torch
from beat_this.inference import load_model
from onnxruntime.quantization import QuantType, quantize_dynamic


class BeatThisLogits(torch.nn.Module):
    def __init__(self, model):
        super().__init__()
        self.model = model

    def forward(self, input_spectrogram):
        output = self.model(input_spectrogram)
        return output["beat"], output["downbeat"]


def sha256(path):
    digest = hashlib.sha256()
    with open(path, "rb") as handle:
        for block in iter(lambda: handle.read(1 << 20), b""):
            digest.update(block)
    return digest.hexdigest()


def peaks(logits):
    padded = np.pad(logits, 3, constant_values=-1000.0)
    windows = np.lib.stride_tricks.sliding_window_view(padded, 7)
    keep = (logits == windows.max(axis=1)) & (logits > 0)
    frames = np.nonzero(keep)[0]
    if frames.size == 0:
        return frames
    deduplicated = [frames[0]]
    for frame in frames[1:]:
        if frame - deduplicated[-1] > 1:
            deduplicated.append(frame)
    return np.array(deduplicated)


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--checkpoint", default="final0")
    parser.add_argument("--out", required=True)
    parser.add_argument("--opset", type=int, default=17)
    args = parser.parse_args()
    os.makedirs(args.out, exist_ok=True)

    torch.manual_seed(0)
    model = BeatThisLogits(load_model(args.checkpoint, device="cpu")).eval()
    float_path = os.path.join(args.out, "beat_this_final0.onnx")
    quantized_path = os.path.join(args.out, "beat_this_final0_q8.onnx")
    example = torch.randn(1, 1500, 128)
    torch.onnx.export(
        model,
        (example,),
        float_path,
        input_names=["input_spectrogram"],
        output_names=["beat", "downbeat"],
        dynamic_axes={
            "input_spectrogram": {1: "time"},
            "beat": {1: "time"},
            "downbeat": {1: "time"},
        },
        opset_version=args.opset,
        dynamo=False,
    )
    onnx.checker.check_model(float_path)
    quantize_dynamic(
        float_path,
        quantized_path,
        op_types_to_quantize=["MatMul"],
        per_channel=True,
        weight_type=QuantType.QInt8,
    )

    rng = np.random.default_rng(1305)
    reference = torch.from_numpy(np.abs(rng.normal(1.5, 1.0, (1, 1500, 128))).astype(np.float32))
    with torch.inference_mode():
        torch_beat, torch_downbeat = (tensor.numpy()[0] for tensor in model(reference))
    report = {"checkpoint": args.checkpoint, "opset": args.opset, "files": {}}
    for path in (float_path, quantized_path):
        session = ort.InferenceSession(path, providers=["CPUExecutionProvider"])
        beat, downbeat = (array[0] for array in session.run(None, {"input_spectrogram": reference.numpy()}))
        reference_peaks = set(peaks(torch_beat).tolist())
        candidate_peaks = set(peaks(beat).tolist())
        union = reference_peaks | candidate_peaks
        report["files"][os.path.basename(path)] = {
            "bytes": os.path.getsize(path),
            "sha256": sha256(path),
            "max_abs_beat_logit_error": float(np.max(np.abs(beat - torch_beat))),
            "max_abs_downbeat_logit_error": float(np.max(np.abs(downbeat - torch_downbeat))),
            "beat_peak_agreement": 1.0 if not union else len(reference_peaks & candidate_peaks) / len(union),
        }
    with open(os.path.join(args.out, "export_report.json"), "w", newline="\n") as handle:
        json.dump(report, handle, indent=2)
    print(json.dumps(report, indent=2))


if __name__ == "__main__":
    main()
