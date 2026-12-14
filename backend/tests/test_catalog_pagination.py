"""Tests for Copernicus OData catalog pagination."""

from __future__ import annotations

from typing import Any, Dict

from subsurface_api.providers import cdse


class _Response:
    status_code = 200
    headers: Dict[str, str] = {}

    def __init__(self, payload: Dict[str, Any]):
        self._payload = payload

    def json(self) -> Dict[str, Any]:
        return self._payload


def _product(product_id: str, day: int) -> Dict[str, Any]:
    return {
        "Id": product_id,
        "Name": f"S2A_MSIL2A_202612{day:02d}T082231_N0510_R021_T40SDB.SAFE",
        "ContentDate": {"Start": f"2026-12-{day:02d}T08:22:31Z"},
        "Attributes": [{"Name": "cloudCover", "Value": 5.0}],
        "ContentLength": 1048576,
    }


def test_search_products_requests_requested_offset_and_returns_next_offset(monkeypatch):
    captured: Dict[str, Any] = {}

    def fake_get(url, params=None, timeout=None, headers=None):
        captured["params"] = params
        return _Response(
            {
                "@odata.count": 7,
                "value": [_product("page-1", 1), _product("page-2", 2)],
            }
        )

    monkeypatch.setattr(cdse.requests, "get", fake_get)
    monkeypatch.setattr(cdse, "_sleep", lambda _: None)

    result = cdse.search_products(
        ring=[(51.0, 35.0), (51.01, 35.0), (51.01, 35.01), (51.0, 35.01)],
        date_from="2026-12-01",
        date_to="2026-12-31",
        max_cloud_percent=30.0,
        max_results=2,
        skip=4,
    )

    assert captured["params"]["$top"] == 2
    assert captured["params"]["$skip"] == 4
    assert result["total_matched"] == 7
    assert [item["id"] for item in result["products"]] == ["page-1", "page-2"]
    assert result["next_skip"] == 6


def test_search_products_has_no_next_page_after_last_odata_slice(monkeypatch):
    def fake_get(url, params=None, timeout=None, headers=None):
        assert params["$skip"] == 6
        return _Response(
            {
                "@odata.count": 7,
                "value": [_product("last-page", 3)],
            }
        )

    monkeypatch.setattr(cdse.requests, "get", fake_get)
    monkeypatch.setattr(cdse, "_sleep", lambda _: None)

    result = cdse.search_products(
        ring=[(51.0, 35.0), (51.01, 35.0), (51.01, 35.01), (51.0, 35.01)],
        date_from="2026-12-01",
        date_to="2026-12-31",
        max_cloud_percent=30.0,
        max_results=2,
        skip=6,
    )

    assert result["next_skip"] is None
