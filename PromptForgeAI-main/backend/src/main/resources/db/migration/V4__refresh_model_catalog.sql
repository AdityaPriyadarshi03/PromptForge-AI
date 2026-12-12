-- Refresh model catalog: gpt-5-mini/gpt-5-nano/gpt-5/o4-mini are deprecated upstream.
-- Adds currently accessible models (verified via /v1/models). Costs NULL where
-- official pricing is unverified — never invent prices.
INSERT INTO models (id, provider, model_name, display_name, input_cost_per_1m, output_cost_per_1m, max_output_tokens, supports_json) VALUES
('11111111-1111-1111-1111-111111111109', 'openai', 'gpt-5.4-mini', 'GPT-5.4 Mini', NULL, NULL, 128000, TRUE),
('11111111-1111-1111-1111-111111111110', 'openai', 'gpt-5.4-nano', 'GPT-5.4 Nano', NULL, NULL,  64000, TRUE),
('11111111-1111-1111-1111-111111111111', 'openai', 'gpt-5.1',      'GPT-5.1',      NULL, NULL, 128000, TRUE),
('11111111-1111-1111-1111-111111111112', 'openai', 'gpt-4o',       'GPT-4o',        2.50, 10.00,  16384, TRUE)
ON CONFLICT (model_name) DO NOTHING;

UPDATE models SET enabled = FALSE
WHERE model_name IN ('gpt-5', 'gpt-5-mini', 'gpt-5-nano', 'o4-mini');
