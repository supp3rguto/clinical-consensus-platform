INSERT INTO models (model_key, display_name, family, provider, version, metadata) VALUES
    ('gpt-4o-mini', 'GPT-4o-mini', 'LLM_CLOUD', 'openai', 'zero-shot-v1', '{"context": "cloud-llm"}'),
    ('gemini-3.5-flash-lite', 'Gemini Flash', 'LLM_CLOUD', 'google', 'zero-shot-v1', '{"context": "cloud-llm"}'),
    ('llama3.2:1b', 'Llama 3.2 (1B Local)', 'LLM_LOCAL', 'ollama', 'zero-shot-v1', '{"context": "local-llm"}'),
    ('tfidf-xgboost', 'TF-IDF + XGBoost', 'CLASSICAL_ML', 'scikit-learn', 'tfidf-v1', '{"vectorizer": "tfidf"}'),
    ('tfidf-random-forest', 'TF-IDF + Random Forest', 'CLASSICAL_ML', 'scikit-learn', 'tfidf-v1', '{"vectorizer": "tfidf"}'),
    ('tfidf-svm', 'TF-IDF + Linear SVM', 'CLASSICAL_ML', 'scikit-learn', 'tfidf-v1', '{"vectorizer": "tfidf"}'),
    ('lexicon-ptbr', 'Suicide Risk Lexicon (PT-BR)', 'LEXICON', 'research-lexicon', 'lexicon-v1', '{"type": "word-base"}')
ON CONFLICT (model_key) DO NOTHING;