FROM python:3.12-slim
RUN pip install --no-cache-dir pyyaml==6.0.2
WORKDIR /app
COPY app.py routes.yaml ./
EXPOSE 8080
CMD ["python", "app.py"]
