"""
Demo agent — Phase 0 end-to-end flow:
  1. Check OPA policy (model allowlist)
  2. Call LiteLLM (if allowed)
  3. Trace with Langfuse
"""
import os
import sys
import requests
from openai import OpenAI
from langfuse import Langfuse

OPENBAO_ADDR = os.getenv("OPENBAO_ADDR", "http://openbao.platform.svc.cluster.local:8200")
OPA_ADDR = os.getenv("OPA_ADDR", "http://opa.platform.svc.cluster.local:8181")
LITELLM_ADDR = os.getenv("LITELLM_ADDR", "http://litellm.platform.svc.cluster.local:4000")
LANGFUSE_HOST = os.getenv("LANGFUSE_HOST", "http://langfuse.platform.svc.cluster.local:3000")
LANGFUSE_PUBLIC_KEY = os.getenv("LANGFUSE_PUBLIC_KEY", "pk-lf-phaire-phase0")
LANGFUSE_SECRET_KEY = os.getenv("LANGFUSE_SECRET_KEY", "sk-lf-phaire-phase0")

MODEL = os.getenv("MODEL", "gemini-flash")
PROMPT = os.getenv("PROMPT", "En une phrase : qu'est-ce qu'une LLM gateway ?")


def opa_check(model: str) -> bool:
    resp = requests.post(
        f"{OPA_ADDR}/v1/data/phaire/llm/allow",
        json={"input": {"model": model}},
        timeout=5,
    )
    resp.raise_for_status()
    result = resp.json().get("result", False)
    return bool(result)


def opa_deny_reason(model: str) -> str:
    resp = requests.post(
        f"{OPA_ADDR}/v1/data/phaire/llm/deny_reason",
        json={"input": {"model": model}},
        timeout=5,
    )
    resp.raise_for_status()
    return resp.json().get("result", "model not allowed")


def main():
    langfuse = Langfuse(
        public_key=LANGFUSE_PUBLIC_KEY,
        secret_key=LANGFUSE_SECRET_KEY,
        host=LANGFUSE_HOST,
    )

    trace = langfuse.trace(name="demo-agent", metadata={"model": MODEL})

    print(f"==> OPA check pour le modèle '{MODEL}'...")
    span_opa = trace.span(name="opa-policy-check", input={"model": MODEL})

    allowed = opa_check(MODEL)
    span_opa.end(output={"allowed": allowed})

    if not allowed:
        reason = opa_deny_reason(MODEL)
        trace.update(output={"blocked": True, "reason": reason})
        langfuse.flush()
        print(f"    BLOQUE par OPA : {reason}")
        sys.exit(1)

    print(f"    Modèle autorisé.")

    print(f"\n==> Appel LiteLLM (modèle : {MODEL})...")
    client = OpenAI(base_url=f"{LITELLM_ADDR}/v1", api_key="no-key-needed")

    generation = trace.generation(
        name="litellm-call",
        model=MODEL,
        input=[{"role": "user", "content": PROMPT}],
    )

    response = client.chat.completions.create(
        model=MODEL,
        messages=[{"role": "user", "content": PROMPT}],
    )
    answer = response.choices[0].message.content

    generation.end(
        output=answer,
        usage={
            "input": response.usage.prompt_tokens if response.usage else 0,
            "output": response.usage.completion_tokens if response.usage else 0,
        },
    )

    trace.update(output={"answer": answer})
    langfuse.flush()

    print(f"    Réponse : {answer}")
    print(f"\nTrace Langfuse : {LANGFUSE_HOST}/trace/{trace.id}")


if __name__ == "__main__":
    main()
