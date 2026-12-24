import os
from flask import Flask
app = Flask(__name__)
db = os.environ.get("DATABASE_URL")
