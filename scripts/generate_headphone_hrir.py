import argparse
import hashlib
from pathlib import Path
import struct

import h5py
import numpy as np


SOURCE_SHA256 = "e6c72a84dd947b5ef75438ab96a9c2a32ed10f033472b9c4c11a49aff00a8a31"


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("source", type=Path)
    parser.add_argument("output", type=Path)
    args = parser.parse_args()
    if hashlib.sha256(args.source.read_bytes()).hexdigest() != SOURCE_SHA256:
        raise ValueError("Unexpected SADIE II D1 source checksum")
    with h5py.File(args.source) as source:
        positions = source["SourcePosition"][:]
        selected = [int(np.argmin((positions[:, 0] - angle) ** 2 + positions[:, 1] ** 2)) for angle in (30, 330)]
        if not np.allclose(positions[selected, :2], [[30, 0], [330, 0]]):
            raise ValueError("Missing frontal speaker measurements")
        if not np.allclose(source["Data.Delay"][:], 0):
            raise ValueError("Unapplied HRIR delays")
        rate = int(source["Data.SamplingRate"][0])
        left, right = source["Data.IR"][selected[0]], source["Data.IR"][selected[1]]
        near = (left[0] + right[1]) * 0.5
        far = (left[1] + right[0]) * 0.5
        data = b"LHR1" + struct.pack("<II", rate, len(near))
        data += np.asarray([near, far], dtype="<f4").tobytes()
    args.output.parent.mkdir(parents=True, exist_ok=True)
    args.output.write_bytes(data)
    print(f"{args.output}: {len(data)} bytes; SHA256 {hashlib.sha256(data).hexdigest()}")


if __name__ == "__main__":
    main()
