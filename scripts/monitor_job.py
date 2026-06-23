#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""Monitor an automation job to completion. Polls status + tails key log lines.
Usage: python scripts/monitor_job.py <jobId>
"""
import sys, json, time, urllib.request, subprocess

JID = sys.argv[1] if len(sys.argv) > 1 else open("data/automation_job.json", encoding="utf-8").read()
JID = json.loads(JID)["jobId"] if JID.strip().startswith("{") else JID
if not JID or JID == "NO_JOBID":
    print("No jobId"); sys.exit(1)

LOG = open("data/job_monitor.jsonl", "a", encoding="utf-8")


def status():
    try:
        r = urllib.request.urlopen(f"http://localhost:8080/api/automation/status/{JID}", timeout=10)
        return json.loads(r.read().decode("utf-8"))
    except Exception as e:
        return {"status": "ERR", "message": str(e)[:100]}


def logs_since(s):
    try:
        out = subprocess.run(["docker", "logs", "novel-backend", "--since", f"{s}s"],
                             capture_output=True, text=True, timeout=25)
        return out.stdout + out.stderr
    except Exception:
        return ""


t0 = time.time()
last_msg = ""
while True:
    s = status()
    st = s.get("status")
    msg = s.get("message", "")
    cur = s.get("currentChapter")
    tot = s.get("totalChapters")
    done = s.get("completedChapters")
    line = f"[{time.strftime('%H:%M:%S')}] status={st} ch={cur}/{tot} done={done} msg={msg}"
    if msg != last_msg:
        print(line, flush=True)
        LOG.write(line + "\n"); LOG.flush()
        last_msg = msg
    if st in ("success", "failed", "stopped"):
        # capture final chapter scores from logs
        lg = logs_since(int(time.time() - t0) + 60)
        scores = [l.strip()[:200] for l in lg.splitlines()
                  if ("质量审" in l or "review" in l.lower() or "score=" in l or "revising" in l or "commit" in l.lower()) and JID[:8] in l]
        LOG.write("FINAL_LOGS:\n" + "\n".join(scores[:30]) + "\n"); LOG.close()
        print("FINAL:", st, msg)
        break
    time.sleep(10)
