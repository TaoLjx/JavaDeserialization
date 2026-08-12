FROM python:3.9-alpine
RUN pip install --no-cache-dir flask dnslib
COPY rogue-server.py /app/rogue-server.py
WORKDIR /app
EXPOSE 9999 5555/udp
CMD ["python", "/app/rogue-server.py"]
