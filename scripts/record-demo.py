"""Records answers of a running API for static/index.html, which shows them when the API is not available.

Usage: python scripts/record-demo.py [API address, default http://localhost:8080]
The questions come from the block "examples" of index.html. Run it again after changing the examples or the API.
"""
import datetime
import json
import pathlib
import re
import sys
import time
import urllib.error
import urllib.parse
import urllib.request

API = (sys.argv[1] if len(sys.argv) > 1 else "http://localhost:8080").rstrip("/")
STATIC = pathlib.Path(__file__).resolve().parent.parent / "src/main/resources/static"
BORDER = "/v1/border/{}?simplify=0.005"
answers = {}


def call(method, path, body=None, required=True):
    """Stores the answer under the key that index.js builds for the same request."""
    text = json.dumps(body, ensure_ascii=False, separators=(",", ":")) if body else None
    key = f"{method} {path}" + (f" {text}" if text else "")
    if key in answers:
        return answers[key]["body"]
    request = urllib.request.Request(API + path, text.encode() if text else None, {"Content-Type": "application/json"}, method=method)
    started = time.monotonic()
    try:
        with urllib.request.urlopen(request, timeout=120) as response:
            status, content = response.status, json.load(response)
    except urllib.error.HTTPError as error:
        if required:
            sys.exit(f"{key} returned {error.code}, nothing was saved")
        status, content = error.code, None
    answers[key] = {"status": status, "ms": round((time.monotonic() - started) * 1000), "body": content}
    print(status, key)
    return content


def border(code):
    if code:
        call("GET", BORDER.format(code), required=False)


page = (STATIC / "index.html").read_text(encoding="utf-8")
examples = json.loads(re.search(r'id="examples">(.*?)</script>', page, re.S)[1])
ranking_limit = re.search(r"RANKING_LIMIT = (\d+)", (STATIC / "index.js").read_text(encoding="utf-8"))[1]

call("GET", "/v1/datasets")
for address in examples["address"]:
    border(call("POST", "/v1/verify-address/parse", {"rawAddress": address})["tercCode"])
for code in examples["unit"]:
    history = call("GET", f"/v1/history/terc/{code}")
    call("GET", f"/v1/terc/{code}/population", required=False)
    call("GET", f"/v1/terc/{code}/statistics", required=False)
    border(code if history["current"] else history["successors"][0]["tercCode"])
for point in examples["point"]:
    latitude, longitude = (float(value) for value in point.split(","))
    border(call("GET", f"/v1/address/reverse?lat={latitude:g}&lon={longitude:g}&limit=8")["commune"]["tercCode"])
for ranking in examples["ranking"]:
    level, metric, descending = ranking.split(",")
    for unit in call("GET", f"/v1/terc/ranking?level={level}&metric={metric}&descending={descending}&limit={ranking_limit}")["units"][:5]:
        border(unit["tercCode"])
for question in examples["ai"]:
    answer = call("POST", "/api/ai/query", {"question": question})
    if answer["degraded"] or not answer["usedTools"]:
        sys.exit(f"Unexpected answer to: {question}\n{answer['answer']}")
    for code in answer["referencedTercCodes"][:10]:
        border(code)

(STATIC / "demo-recordings.json").write_text(
    json.dumps({"recordedAt": datetime.date.today().isoformat(), "answers": answers}, ensure_ascii=False, separators=(",", ":")) + "\n", encoding="utf-8")
print(len(answers), "answers saved")
