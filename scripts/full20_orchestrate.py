#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""Orchestrate the full fixed 20-chapter run end-to-end:
1) poll the automation job to completion
2) export to Node project dir
3) run book_reviewer, capture final score
Logs to data/full20_orchestrate.log
"""
import json, time, subprocess, urllib.request, sys

JID = json.load(open("data/full20_job.json", encoding="utf-8"))["jobId"]
LOG = open("data/full20_orchestrate.log", "a", encoding="utf-8")
ROOT = "D:/AiProject/BestNovel"

def log(m):
    line = f"[{time.strftime('%H:%M:%S')}] {m}"
    print(line, flush=True); LOG.write(line + "\n"); LOG.flush()

def status(jid):
    try:
        r = urllib.request.urlopen(f"http://localhost:8080/api/automation/status/{jid}", timeout=10)
        return json.loads(r.read().decode("utf-8"))
    except Exception as e:
        return {"status": "ERR", "message": str(e)[:100]}

def run(cmd, **kw):
    return subprocess.run(cmd, capture_output=True, text=True, timeout=kw.get("timeout", 600), cwd=kw.get("cwd"))

# 1) poll job
log(f"Polling job {JID} to completion...")
t0 = time.time()
while time.time() - t0 < 7200:
    s = status(JID)
    log(f"status={s.get('status')} cur={s.get('currentChapter')} done={s.get('completedChapters')} msg={s.get('message','')[:50]}")
    if s.get("status") in ("success", "failed", "stopped"):
        log(f"JOB ENDED: {s.get('status')} {s.get('message','')[:80]}")
        break
    time.sleep(60)

if s.get("status") != "success":
    log("Job did not succeed; aborting orchestration.")
    LOG.close(); sys.exit(1)

# 2) export
log("Exporting to Node project dir...")
e = run(["python", "scripts/export_to_node_project.py", "5", "projects/qimiao-7sec", "20"], cwd=ROOT, timeout=120)
log("export stdout tail:\n" + e.stdout[-800:])

# 3) book_reviewer
log("Running book_reviewer (full LLM review)...")
br = run(["python", "scripts/maintenance/book_reviewer.py",
          "--project", f"{ROOT}/projects/qimiao-7sec", "--start", "1", "--end", "20", "--workers", "2"],
         cwd=f"{ROOT}/Node", timeout=900)
log("book_reviewer stdout:\n" + br.stdout[-1500:])
if br.stderr:
    log("book_reviewer stderr tail:\n" + br.stderr[-400:])

# read final score
import pathlib
for p in [pathlib.Path(f"{ROOT}/projects/qimiao-7sec/reports/book_review/final_book_review.json")]:
    if p.exists():
        d = json.load(open(p, encoding="utf-8"))
        log(f"FINAL BOOK SCORE: {d.get('overall_score')} verdict={d.get('verdict')}")
LOG.close()
log("ORCHESTRATION_DONE")
