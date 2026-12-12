-- Seed supported model catalog. Prices are USD per 1M tokens (OpenAI list pricing;
-- verify current pricing at https://openai.com/api/pricing before production use).
INSERT INTO models (id, provider, model_name, display_name, input_cost_per_1m, output_cost_per_1m, max_output_tokens, supports_json) VALUES
('11111111-1111-1111-1111-111111111101', 'openai', 'gpt-5',        'GPT-5',              1.25, 10.00, 128000, TRUE),
('11111111-1111-1111-1111-111111111102', 'openai', 'gpt-5-mini',   'GPT-5 Mini',         0.25,  2.00, 128000, TRUE),
('11111111-1111-1111-1111-111111111103', 'openai', 'gpt-5-nano',   'GPT-5 Nano',         0.05,  0.40,  64000, TRUE),
('11111111-1111-1111-1111-111111111104', 'openai', 'gpt-4.1',      'GPT-4.1',            2.00,  8.00,  32768, TRUE),
('11111111-1111-1111-1111-111111111105', 'openai', 'gpt-4.1-mini', 'GPT-4.1 Mini',       0.40,  1.60,  32768, TRUE),
('11111111-1111-1111-1111-111111111106', 'openai', 'gpt-4o-mini',  'GPT-4o Mini',        0.15,  0.60,  16384, TRUE),
('11111111-1111-1111-1111-111111111107', 'openai', 'o4-mini',      'o4-mini (reasoning)',1.10,  4.40,  100000,TRUE),
('11111111-1111-1111-1111-111111111108', 'openai', 'text-embedding-3-small', 'text-embedding-3-small', 0.02, 0.00, NULL, FALSE);
