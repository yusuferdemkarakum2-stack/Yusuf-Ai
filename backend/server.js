import express from 'express';
import multer from 'multer';

const app = express();
const upload = multer({ storage: multer.memoryStorage(), limits: { fileSize: 12 * 1024 * 1024 } });
app.use(express.json({ limit: '1mb' }));

const PORT = process.env.PORT || 3000;
const FISH_KEY = process.env.FISH_AUDIO_API_KEY;
const PROVIDER = (process.env.AI_PROVIDER || 'groq').toLowerCase();
const AI_KEY = PROVIDER === 'openrouter' ? process.env.OPENROUTER_API_KEY : process.env.GROQ_API_KEY;
const AI_MODEL = process.env.AI_MODEL || (PROVIDER === 'openrouter' ? 'openai/gpt-oss-20b:free' : 'openai/gpt-oss-20b');
const AI_URL = PROVIDER === 'openrouter'
  ? 'https://openrouter.ai/api/v1/chat/completions'
  : 'https://api.groq.com/openai/v1/chat/completions';

app.get('/health', (_req, res) => res.json({
  name: 'Yusuf AI Mimic API',
  status: 'online',
  provider: PROVIDER,
  ai_configured: Boolean(AI_KEY),
  fish_audio_configured: Boolean(FISH_KEY)
}));

app.post('/voice/clone', upload.single('audio'), async (req, res) => {
  try {
    if (!FISH_KEY) return res.status(503).json({ error: 'Fish Audio key is not configured on the backend.' });
    if (!req.file) return res.status(400).json({ error: 'Audio file is required.' });
    if (req.body.consent !== 'true') return res.status(400).json({ error: 'Voice-owner consent is required.' });
    const form = new FormData();
    form.append('type', 'tts');
    form.append('title', 'Yusuf AI - Private User Voice');
    form.append('visibility', 'private');
    form.append('train_mode', 'fast');
    form.append('voices', new Blob([req.file.buffer], { type: req.file.mimetype || 'audio/mp4' }), req.file.originalname || 'voice-sample.m4a');
    const upstream = await fetch('https://api.fish.audio/model', {
      method: 'POST', headers: { Authorization: `Bearer ${FISH_KEY}` }, body: form
    });
    const body = await upstream.json().catch(() => ({}));
    if (!upstream.ok) return res.status(upstream.status).json({ error: body.message || body.error || 'Fish Audio voice creation failed.' });
    const voiceId = body._id || body.id;
    if (!voiceId) return res.status(502).json({ error: 'Fish Audio did not return a voice ID.' });
    res.json({ voice_id: voiceId, visibility: 'private' });
  } catch (_error) { res.status(500).json({ error: 'Voice creation failed.' }); }
});

app.post('/voice/speak', async (req, res) => {
  try {
    if (!FISH_KEY) return res.status(503).json({ error: 'Fish Audio key is not configured on the backend.' });
    const { text, voice_id } = req.body || {};
    if (typeof text !== 'string' || !text.trim() || text.length > 3000) return res.status(400).json({ error: 'Text must be 1-3000 characters.' });
    if (typeof voice_id !== 'string' || !voice_id.trim()) return res.status(400).json({ error: 'A saved voice ID is required.' });
    const upstream = await fetch('https://api.fish.audio/v1/tts', {
      method: 'POST',
      headers: { Authorization: `Bearer ${FISH_KEY}`, 'Content-Type': 'application/json', model: 's3-pro' },
      body: JSON.stringify({ text, reference_id: voice_id, format: 'mp3' })
    });
    if (!upstream.ok) {
      const detail = await upstream.text().catch(() => '');
      return res.status(upstream.status).json({ error: detail.slice(0, 500) || 'Fish Audio speech generation failed.' });
    }
    res.setHeader('Content-Type', 'audio/mpeg');
    res.setHeader('Cache-Control', 'no-store');
    res.send(Buffer.from(await upstream.arrayBuffer()));
  } catch (_error) { res.status(500).json({ error: 'Speech generation failed.' }); }
});

app.post('/chat', async (req, res) => {
  try {
    if (!AI_KEY) return res.status(503).json({ error: `${PROVIDER} API key is not configured on the backend.` });
    const { message, history = [] } = req.body || {};
    if (typeof message !== 'string' || !message.trim()) return res.status(400).json({ error: 'Message is required.' });
    const messages = [
      { role: 'system', content: 'Sen Yusuf AI Mimic adlı Türkçe konuşan yardımcı asistansın. Kullanıcının sağladığı bağlamı kullan; bilmediğin şeyleri uydurma. Kısa, doğal ve yararlı yanıt ver.' },
      ...history.filter(x => x && ['user', 'assistant'].includes(x.role) && typeof x.content === 'string').slice(-12),
      { role: 'user', content: message }
    ];
    const headers = { Authorization: `Bearer ${AI_KEY}`, 'Content-Type': 'application/json' };
    if (PROVIDER === 'openrouter') {
      headers['HTTP-Referer'] = process.env.APP_URL || 'https://github.com/yusuferdemkarakum2-stack/Yusuf-Ai';
      headers['X-Title'] = 'Yusuf AI Mimic';
    }
    const upstream = await fetch(AI_URL, {
      method: 'POST', headers,
      body: JSON.stringify({ model: AI_MODEL, messages, temperature: 0.7 })
    });
    const data = await upstream.json().catch(() => ({}));
    if (!upstream.ok) return res.status(upstream.status).json({ error: data.error?.message || data.message || `${PROVIDER} request failed.` });
    const reply = data.choices?.[0]?.message?.content;
    res.json({ reply: typeof reply === 'string' ? reply : 'Yanıt alınamadı.', provider: PROVIDER, model: AI_MODEL });
  } catch (_error) { res.status(500).json({ error: 'Chat request failed.' }); }
});

app.listen(PORT, () => console.log(`Yusuf AI API listening on ${PORT}; provider=${PROVIDER}; model=${AI_MODEL}`));
