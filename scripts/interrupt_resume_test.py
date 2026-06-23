#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""Interrupt/resume test for Batch B.
- Wait until ch4 completes and ch5 starts (mid-batch).
- STOP the job via /api/automation/{jobId}/stop (simulates the UI stop button).
- Verify checkpoint state.
- Then a separate step will restart from ch4 and confirm it SKIPS committed chapters (ch4 done) and resumes.
"""
import sys, json, time, urllib.request, subprocess

JID = open("data/batch_b_job.json", encoding="utf-8")
import json as _j
JID = _j.load(JID)["jobId"]
LOG = open("data/interrupt_resume.log", "a", encoding="utf-8")
def log(m):
    line = f"[{time.strftime('%H:%M:%S')}] {m}"
    print(line, flush=True); LOG.write(line + "\n"); LOG.flush()

def status():
    try:
        r = urllib.request.urlopen(f"http://localhost:8080/api/automation/status/{JID}", timeout=10)
        return _j.loads(r.read().decode("utf-8"))
    except Exception as e:
        return {"status": "ERR", "message": str(e)[:100]}


def stop():
    req = urllib.request.Request(f"http://localhost:8080/api/automation/{JID}/stop",
                                 data=b"", method="POST")
    try:
        r = urllib.request.urlopen(req, timeout=10)
        return _j.loads(r.read().decode("utf-8"))
    except Exception as e:
        return {"ERR": str(e)[:200]}


log(f"Batch B jobId={JID}. Waiting for ch4 to complete + ch5 to start...")
# wait until completedChapters>=1 (ch4 done) AND currentChapter>=5
t0 = time.time()
while time.time() - t0 < 900:
    s = status()
    log(f"status={s.get('status')} cur={s.get('currentChapter')} done={s.get('completedChapters')} msg={s.get('message','')[:60]}")
    if s.get("completedChapters", 0) >= 1 and (s.get("currentChapter") or 0) >= 5:
        log("Reached mid-batch (ch4 done, ch5 generating). Triggering STOP.")
        break
    if s.get("status") in ("success", "failed"):
        log(f"Job ended unexpectedly: {s.get('status')}. Aborting interrupt test."); LOG.close(); sys.exit(2)
    time.sleep(20)

# STOP
log(f"STOP response: {stop()}")
time.sleep(3)
s2 = status()
log(f"post-stop status: {s2.get('status')} cur={s2.get('currentChapter')} done={s2.get('completedChapters')}")

# capture checkpoint evidence from logs
out = subprocess.run(["docker", "logs", "novel-backend", "--since", "600s"],
                     capture_output=True, text=True, timeout=25)
cp = [l.strip()[:180] for l in (out.stdout + out.stderr).splitlines()
      if ("stopped by user" in l or "checkpoint" in l.lower() or "已完成(commit_applied" in l or JID[:8] in l and ("chapter 4" in l or "chapter 5" in l))]
log("CHECKPOINT EVIDENCE:\n" + "\n".join(cp[-15:]))
LOG.close()
print("INTERRUPT_DONE")
