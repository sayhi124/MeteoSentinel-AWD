FROM python:3.12-slim
WORKDIR /app
COPY Infrastructure/embeddings/requirements.txt ./
RUN pip install --no-cache-dir -r requirements.txt
COPY Infrastructure/embeddings/download.py ./
RUN python download.py
COPY Infrastructure/embeddings/app.py ./
RUN useradd --system worker
USER worker
EXPOSE 8090
CMD ["uvicorn","app:app","--host","0.0.0.0","--port","8090"]
