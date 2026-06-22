import logging
from typing import Any, Dict, List

import httpx

from app.config import settings

logger = logging.getLogger(__name__)


class BackendClient:
    def __init__(self, cfg=None):
        cfg = cfg or settings
        self.client = httpx.AsyncClient(
            base_url=cfg.BACKEND_BASE_URL, timeout=cfg.HTTP_TIMEOUT
        )

    async def _get_fallback(self, paths: List[str]) -> Any:
        last = None
        for path in paths:
            try:
                r = await self.client.get(path)
                r.raise_for_status()
                return r.json()
            except Exception as e:
                last = e
        raise last

    async def get_context_pack(self, pack_id):
        return await self._get_fallback(
            [
                f"/api/internal/context-packs/{pack_id}",
                f"/api/context-packs/{pack_id}",
            ]
        )

    async def get_chapter_version(self, version_id):
        return await self._get_fallback(
            [
                f"/api/internal/chapter-versions/{version_id}",
                f"/api/chapter-versions/{version_id}",
            ]
        )

    async def get_chapter(self, chapter_id):
        return await self._get_fallback(
            [f"/api/internal/chapters/{chapter_id}", f"/api/chapters/{chapter_id}"]
        )

    async def update_chapter(self, chapter_id, payload):
        r = await self.client.put(f"/api/internal/chapters/{chapter_id}", json=payload)
        r.raise_for_status()
        return r.json()

    async def get_project(self, project_id):
        return await self._get_fallback([f"/api/projects/{project_id}"])

    async def get_bible(self, project_id):
        return await self._get_fallback([f"/api/projects/{project_id}/bible"])

    async def get_tasks(self, project_id):
        return await self._get_fallback([f"/api/projects/{project_id}/tasks"])

    async def get_characters(self, project_id):
        return await self._get_fallback([f"/api/projects/{project_id}/characters"])

    async def get_foreshadowings(self, project_id):
        return await self._get_fallback([f"/api/projects/{project_id}/foreshadowings"])

    async def get_plot_threads(self, project_id):
        return await self._get_fallback([f"/api/projects/{project_id}/plot-threads"])

    async def get_chapters(self, project_id):
        return await self._get_fallback([f"/api/projects/{project_id}/chapters"])

    async def get_style_profile(self, project_id):
        try:
            return await self._get_fallback([f"/api/projects/{project_id}/style-profile"])
        except Exception:
            return None

    async def get_forbidden_phrases(self, project_id):
        try:
            return await self._get_fallback(
                [f"/api/projects/{project_id}/forbidden-phrases"]
            )
        except Exception:
            return []

    async def submit_job_result(self, job_id: str, payload: Dict[str, Any]):
        r = await self.client.post(
            f"/api/internal/jobs/{job_id}/result", json=payload
        )
        r.raise_for_status()
        return r.json()

    async def create_context_pack_items(self, pack_id, items: List[Dict[str, Any]]):
        r = await self.client.post(
            f"/api/internal/context-packs/{pack_id}/items", json=items
        )
        r.raise_for_status()
        return r.json()

    async def update_context_pack(self, pack_id, payload: Dict[str, Any]):
        r = await self.client.put(
            f"/api/internal/context-packs/{pack_id}", json=payload
        )
        r.raise_for_status()
        return r.json()

    async def create_chapter_commit(self, payload: Dict[str, Any]):
        r = await self.client.post("/api/internal/chapter-commits", json=payload)
        r.raise_for_status()
        return r.json()

    async def update_chapter_version(self, version_id, payload: Dict[str, Any]):
        r = await self.client.put(
            f"/api/internal/chapter-versions/{version_id}", json=payload
        )
        r.raise_for_status()
        return r.json()

    async def create_embedding(self, payload: Dict[str, Any]):
        r = await self.client.post("/api/internal/embeddings", json=payload)
        r.raise_for_status()
        return r.json()

    async def close(self):
        await self.client.aclose()
