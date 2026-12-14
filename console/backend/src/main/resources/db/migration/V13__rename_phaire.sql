-- ADR-016 : le projet s'appelle désormais Phaire. Les paquets Rego passent de
-- aigateway.* à phaire.* (le gateway interroge /v1/data/phaire/...), y compris dans les
-- politiques éditées depuis la console : sans ce renommage, elles ne seraient plus évaluées.
UPDATE policies
SET content = replace(replace(content, 'package aigateway.', 'package phaire.'),
                      'data.aigateway.', 'data.phaire.')
WHERE content LIKE '%aigateway.%';

UPDATE console_users SET display_name = 'Admin Phaire'
WHERE id = '00000000-0000-0000-0000-000000000001' AND display_name = 'Admin AIGateway';
