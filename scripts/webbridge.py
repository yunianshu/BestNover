#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""UTF-8-safe client for the kimi-webbridge daemon (localhost:10086).

curl on Windows corrupts CJK bytes sent via -d; this Python client preserves
them so Chinese text reaches the real browser correctly.

Usage:
    from webbridge import WB
    wb = WB(session="qimiao")
    wb.navigate("http://localhost:3000/outlines")
    wb.fill("@e12", "七秒记忆")          # @e ref or CSS
    wb.click("@e16")
    txt = wb.evaluate("document.body.innerText.slice(0,500)")
"""
import json
import urllib.request
import urllib.error

DAEMON = "http://127.0.0.1:10086"


class WB:
    def __init__(self, session="default"):
        self.session = session

    def _cmd(self, action, **args):
        body = {"action": action, "args": args, "session": self.session}
        req = urllib.request.Request(
            DAEMON + "/command",
            data=json.dumps(body, ensure_ascii=False).encode("utf-8"),
            headers={"Content-Type": "application/json"},
            method="POST",
        )
        try:
            resp = urllib.request.urlopen(req, timeout=60)
            data = json.loads(resp.read().decode("utf-8"))
        except urllib.error.HTTPError as e:
            return {"ok": False, "error": {"body": e.read().decode("utf-8", errors="replace")[:400]}}
        if not data.get("ok"):
            return data
        return data["data"]

    def navigate(self, url, new_tab=False, group_title=None):
        return self._cmd("navigate", url=url, newTab=new_tab, group_title=group_title)

    def fill(self, selector, value):
        return self._cmd("fill", selector=selector, value=value)

    def click(self, selector):
        return self._cmd("click", selector=selector)

    def evaluate(self, code):
        r = self._cmd("evaluate", code=code)
        return r.get("value") if isinstance(r, dict) and "value" in r else r

    def snapshot(self):
        return self._cmd("snapshot")

    def screenshot(self, path, fmt="png", quality=80, selector=None):
        import base64
        args = {"format": fmt, "quality": quality}
        if selector:
            args["selector"] = selector
        r = self._cmd("screenshot", **args)
        if isinstance(r, dict) and r.get("data"):
            with open(path, "wb") as f:
                f.write(base64.b64decode(r["data"]))
            return path
        return r


if __name__ == "__main__":
    wb = WB("qimiao")
    print("status check via navigate:", wb.navigate("http://localhost:3000/outlines"))
