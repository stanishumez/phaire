-- ADR-013 : anglais langue de référence. Traduit les libellés et le commentaire Rego
-- des politiques pré-seedées, uniquement si elles n'ont jamais été éditées depuis la console.
UPDATE policies SET label = 'LLM — Model allowlist'
WHERE id = 'llm-allowlist' AND updated_by = 'system';

UPDATE policies
SET label = 'MCP — Tool allowlist',
    content = replace(content,
        '# ADR-012 — décision structurée pour tools/call, liste visible pour tools/list.',
        '# ADR-012 — structured decision for tools/call, visible list for tools/list.')
WHERE id = 'mcp-allowlist' AND updated_by = 'system';
