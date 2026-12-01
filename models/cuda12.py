"""Import before ctranslate2 when running on GPU.

WHY: the ctranslate2 wheel needs the CUDA 12 runtime/cuBLAS, while torch in this env ships CUDA 13.
Preloading the nvidia-*-cu12 wheels' libraries makes ctranslate2's dlopen find them. Never import
transformers/torch in the same process as a GPU ctranslate2 model (their CUDA 13 runtime breaks it).
"""
import ctypes
import glob
import sys

for _lib in ("cuda_runtime/lib/libcudart.so.12", "cublas/lib/libcublasLt.so.12", "cublas/lib/libcublas.so.12"):
    for _path in glob.glob(f"{sys.prefix}/lib/python*/site-packages/nvidia/{_lib}"):
        ctypes.CDLL(_path, mode=ctypes.RTLD_GLOBAL)
