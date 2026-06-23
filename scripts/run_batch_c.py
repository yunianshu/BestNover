#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""Wait for Batch B resume to finish, then start Batch C (ch11-20) and run to completion.
Logs everything. Designed to run in background.
"""
import sys, json, time, urllib.request, subprocess

LOG = open("data/batch_c_driver.log", "a", encoding="utf-8")
def log(m):
    line = f"[{time.strftime('%H:%M:%S')}] {m}"
    print(line, flush=True); LOG.write(line + "\n"); LOG.flush()

BATCHB = "335d8cde-c62c-4f53-b085-ceeda8a2bbdc"

def status(jid):
    try:
        r = urllib.request.urlopen(f"http://localhost:8080/api/automation/status/{jid}", timeout=10)
        return json.loads(r.read().decode("utf-8"))
    except Exception as e:
        return {"status": "ERR", "message": str(e)[:100]}

def start(start_ch, count):
    body = json.dumps({"projectId":5,"contextPackId":15,"startChapterNo":start_ch,
                       "chapterCount":count,"mode":"draft"}, ensure_ascii=False).encode("utf-8")
    req = urllib.request.Request("http://localhost:8080/api/automation/start",
                                 data=body, headers={"Content-Type":"application/json"}, method="POST")
    return json.loads(urllib.request.urlopen(req, timeout=15).read().decode("utf-8"))

# 1) wait for Batch B to finish
log("Waiting for Batch B resume to finish...")
t0 = time.time()
while time.time() - t0 < 3600:
    s = status(BATCHB)
    log(f"BatchB: status={s.get('status')} cur={s.get('currentChapter')} done={s.get('completedChapters')}")
    if s.get("status") in ("success", "failed", "stopped"):
        log(f"Batch B ended: {s.get('status')} {s.get('message','')[:60]}")
        break
    time.sleep(30)

# 2) start Batch C (ch11-20)
log("Starting Batch C (ch11-20)...")
r = start(11, 10)
C = r["jobId"]
log(f"Batch C jobId={C}")
with open("data/batch_c_job.json","w") as f: json.dump({"jobId":C}, f)

# 3) monitor Batch C to completion
while True:
    s = status(C)
    log(f"BatchC: status={s.get('status')} cur={s.get('currentChapter')} done={s.get('completedChapters')} msg={s.get('message','')[:50]}")
    if s.get("status") in ("success","failed","stopped"):
        log(f"Batch C FINAL: {s.get('status')} {s.get('message','')[:80]}")
        break
    time.sleep(45)
LOG.close()
log("ALL_BATCHES_DONE")
print("ALL_BATCHES_DONE")
