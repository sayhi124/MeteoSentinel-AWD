import numpy as np
import onnxruntime as ort
from tokenizers import Tokenizer
from fastapi import FastAPI
from pydantic import BaseModel,Field
MODEL='sentence-transformers/paraphrase-multilingual-MiniLM-L12-v2'
options=ort.SessionOptions();options.intra_op_num_threads=2;options.inter_op_num_threads=1
session=ort.InferenceSession('/models/model.onnx',sess_options=options,providers=['CPUExecutionProvider'])
tokenizer=Tokenizer.from_file('/models/tokenizer.json')
tokenizer.enable_truncation(max_length=128);tokenizer.enable_padding(pad_id=0,pad_token='[PAD]')
app=FastAPI(title='Internal multilingual embedding worker')
class Input(BaseModel):
    texts:list[str]=Field(min_length=1,max_length=32)
@app.get('/health')
def health():return {'status':'UP','model':MODEL,'dimensions':384}
@app.post('/embed')
def embed(body:Input):
    from fastapi import HTTPException
    if any(not t.strip() or len(t)>4000 for t in body.texts):raise HTTPException(400,'Text must contain 1–4000 characters')
    tokens=tokenizer.encode_batch(body.texts)
    inputs={'input_ids':np.array([t.ids for t in tokens],dtype=np.int64),
            'attention_mask':np.array([t.attention_mask for t in tokens],dtype=np.int64),
            'token_type_ids':np.array([t.type_ids for t in tokens],dtype=np.int64)}
    output=session.run(None,{i.name:inputs[i.name] for i in session.get_inputs()})[0]
    mask=inputs['attention_mask'][...,None]
    vectors=(output*mask).sum(axis=1)/np.maximum(mask.sum(axis=1),1)
    vectors=vectors/np.maximum(np.linalg.norm(vectors,axis=1,keepdims=True),1e-9)
    return {'model':MODEL,'dimensions':384,'vectors':vectors.tolist()}
