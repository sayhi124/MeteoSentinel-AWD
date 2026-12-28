from pathlib import Path
from urllib.request import urlretrieve
import time
MODEL='sentence-transformers/paraphrase-multilingual-MiniLM-L12-v2'
REVISION='e8f8c211226b894fcb81acc59f3b34ba3efd5f42'
root=Path('/models');root.mkdir(exist_ok=True)
for remote,local in [('tokenizer.json','tokenizer.json'),('onnx/model_quint8_avx2.onnx','model.onnx')]:
    for attempt in range(5):
        try:
            urlretrieve(f'https://huggingface.co/{MODEL}/resolve/{REVISION}/{remote}',root/local)
            break
        except Exception:
            if attempt==4:raise
            time.sleep(2**attempt)
