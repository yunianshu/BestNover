#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""Orchestrate master-outline 20-chapter run: poll -> export -> normalize -> book_reviewer."""
import json, time, subprocess, urllib.request, sys, pathlib, shutil

JID = json.load(open("data/master20_job.json", encoding="utf-8"))["jobId"]
ROOT = "D:/AiProject/BestNovel"
LOG = open("data/master20_orchestrate.log", "a", encoding="utf-8")

def log(m):
    line = "[" + time.strftime("%H:%M:%S") + "] " + m
    print(line, flush=True); LOG.write(line + "\n"); LOG.flush()

def status(jid):
    try:
        return json.loads(urllib.request.urlopen("http://localhost:8080/api/automation/status/" + jid, timeout=10).read().decode())
    except Exception as e:
        return {"status": "ERR", "message": str(e)[:100]}

def run(cmd, cwd, t):
    return subprocess.run(cmd, capture_output=True, text=True, timeout=t, cwd=cwd)

log("Polling " + JID + "...")
t0 = time.time()
while time.time() - t0 < 8000:
    s = status(JID)
    log("status=" + str(s.get("status")) + " cur=" + str(s.get("currentChapter")) + " done=" + str(s.get("completedChapters")))
    if s.get("status") in ("success", "failed", "stopped"):
        log("JOB ENDED: " + str(s.get("status")))
        break
    time.sleep(90)

if s.get("status") != "success":
    log("Job not success; aborting."); LOG.close(); sys.exit(1)

log("Exporting...")
e = run(["python", "scripts/export_to_node_project.py", "5", "projects/qimiao-7sec", "20"], ROOT, 120)
log("export: " + e.stdout[-300:])

log("Normalizing...")
n = run(["python", "scripts/normalize_chapters.py"], ROOT, 120)
log("normalize: " + n.stdout[-300:])

shutil.rmtree(ROOT + "/projects/qimiao-7sec/reports/book_review", ignore_errors=True)
log("Running book_reviewer...")
br = run(["python", "scripts/maintenance/book_reviewer.py", "--project", ROOT + "/projects/qimiao-7sec", "--start", "1", "--end", "20", "--workers", "2"], ROOT + "/Node", 900)
log("book_reviewer:\n" + br.stdout[-800:])

p = pathlib.Path(ROOT + "/projects/qimiao-7sec/reports/book_review/final_book_review.json")
if p.exists():
    d = json.load(open(p, encoding="utf-8"))
    log("*** FINAL BOOK SCORE: " + str(d.get("overall_score")) + " verdict=" + str(d.get("verdict")) + " ***")
LOG.close()
log("ORCHESTRATION_DONE")
