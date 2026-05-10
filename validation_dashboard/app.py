"""
ARCADIA Validation Dashboard — Standalone Flask app (port 5001)
Run with: python validation_dashboard/app.py
"""
from flask import Flask, jsonify, render_template, request
import sys
import os
import json
from datetime import datetime

sys.path.insert(0, os.path.dirname(__file__))
from db import init_db, insert_run, get_runs, get_latest_run

app = Flask(__name__)
init_db()


def compute_health_score(errors, warnings):
    return max(0, 100 - (errors * 10) - (warnings * 3))


def score_color(score):
    if score >= 80:
        return "#3fb950"   # green
    elif score >= 50:
        return "#d29922"   # yellow
    else:
        return "#f85149"   # red


@app.route("/")
def index():
    latest  = get_latest_run()
    history = get_runs(10)

    health_score = compute_health_score(latest["errors"], latest["warnings"]) if latest else None
    color        = score_color(health_score) if health_score is not None else "#8b949e"

    # Circumference of the SVG ring (r = 54)
    circumference = 339.29
    dash_offset   = circumference * (1 - (health_score or 0) / 100)

    # Annotate history with health scores
    for run in history:
        run["health_score"] = compute_health_score(run["errors"], run["warnings"])
        run["color"]        = score_color(run["health_score"])

    return render_template(
        "index.html",
        latest=latest,
        history=history,
        health_score=health_score,
        color=color,
        circumference=circumference,
        dash_offset=dash_offset,
    )


@app.route("/api/run", methods=["POST"])
def run_validation():
    """Trigger validation directly via Py4J and store result."""
    try:
        from py4j.java_gateway import JavaGateway, GatewayParameters
        gateway = JavaGateway(gateway_parameters=GatewayParameters(port=25333))
        hands   = gateway.entry_point

        raw = str(hands.validateModel(""))

        # timedExecute wraps the result: {"tool":..., "result": "<inner JSON>"}
        result_str = raw
        if raw.startswith("{") and '"result":' in raw:
            outer      = json.loads(raw)
            result_str = outer.get("result", raw)

        data      = json.loads(result_str)
        timestamp = datetime.now().strftime("%Y-%m-%d %H:%M:%S")

        insert_run(
            timestamp  = timestamp,
            status     = data.get("status", "UNKNOWN"),
            total      = data.get("total", 0),
            errors     = data.get("errors", 0),
            warnings   = data.get("warnings", 0),
            issues_json= data.get("issues", []),
            source     = "dashboard",
        )
        return jsonify({"success": True, "timestamp": timestamp})

    except Exception as e:
        return jsonify({"success": False, "error": str(e)}), 500


@app.route("/api/latest")
def api_latest():
    latest = get_latest_run()
    if not latest:
        return jsonify({"status": "NO_DATA"})
    latest["health_score"] = compute_health_score(latest["errors"], latest["warnings"])
    latest["color"]        = score_color(latest["health_score"])
    return jsonify(latest)


if __name__ == "__main__":
    print("[Validation Dashboard] Starting on http://localhost:5001")
    app.run(port=5001, debug=False)
