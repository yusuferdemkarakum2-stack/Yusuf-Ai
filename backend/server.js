import express from 'express';
import multer from 'multer';

const app = express();
const upload = multer({ storage: multer.memoryStorage(), limits: { fileSize: 12 * 1024 * 1024 } });
app.use(express.json({ limit: '1mb' }));

const PORT = process.env.PORT || 3000;
const FISH_KEY = process.env.FISH_AUDIO_API_KEY;
const GROQ_KEY = process.env.GROQ_API_KEY;
const FISH_BASE = 'https://api.fish.audio';

app.get('/health', (_req, res) => res.json({ name: 'Yusuf AI Mimic API', status: 'online' }));

app.post('/voice/clone', upload.single('audio'), async (req, res) => {
  try {
    if (!FISH_KEY) return res.status(503).json({ error: 'Fish Audio key is not configured on the backend.' });
    if (!req.file) return res.status(400).json({ error: 'Audio file is required.' });
    if (req.body.consent !== 'true') return res.status(400).json({ error: 'Voice-owner consent is required.' });
    const form = new FormData();
    form.append('type', 'tts');
    form.append('title', 'Yusuf AI - User Voice');
    form.append('visibility', 'private');
    form.append('train_mode', 'fast');
    form.append('voices', new Blob([req.file.buffer], { type: req.file.mimetype || 'audio/mp4' }), req.file.originalname || 'voice-sample.m4a');
    const upstream = await fetch(`${FISH_BASE}/model`, { method: 'POST', headers: { Authorization: `Bearer ${FISH_KEY}` }, body: form });
    const body = await upstream.json().catch(() => ({}));
    if (!upstream.ok) return res.status(upstream.status).json({ error: body.message || 'Fish Audio voice creation failed.' });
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
    const upstream = await fetch(`${FISH_BASE}/v1/tts`, { method: 'POST', headers: { Authorization: `Bearer ${FISH_KEY}`, 'Content-Type': 'application/json', model: 's3-pro' }, body: JSON.stringify({ text, reference_id: voice_id, format: 'mp3' }) });
    if (!upstream.ok) return res.status(upstream.status).json({ error: 'Fish Audio speech generation failed.' });
    res.setHeader('Content-Type', 'audio/mpeg');
    res.setHeader('Cache-Control', 'no-store');
    res.send(Buffer.from(await upstream.arrayBuffer()));
  } catch (_error) { res.status(500).json({ error: 'Speech generation failed.' }); }
});

app.post('/chat', async (req, res) => {
  try {
    if (!GROQ_KEY) return res.status(503).json({ error: 'Groq key is not configured on the backend.' });
    const { message, history = [] } = req.body || {};
    if (typeof message !== 'string' || !message.trim()) return res.status(400).json({ error: 'Message is required.' });
    const messages = [
      { role: 'system', content: 'Sen Yusuf AI adlı Türkçe konuşan yardımcı asistansın. Önceki mesajlardan verilen bağlamı kullan; bilmediğin şeyleri uydurma. Sesli çıktı yapay zekâ tarafından üretilmiştir.' },
      ...history.filter(x => x && ['user','assistant'].includes(x.role) && typeof x.content === 'string').slice(-12),
      { role: 'user', content: message }
    ];
    const upstream = await fetch('https://api.groq.com/openai/v1/chat/completions', { method: 'POST', headers: { Authorization: `Bearer ${GROQ_KEY}`, 'Content-Type': 'application/json' }, body: JSON.stringify({ model: 'openai/gpt-oss-20b', messages, temperature: 0.7 }) });
    const data = await upstream.json().catch(() => ({}));
    if (!upstream.ok) return res.status(upstream.status).json({ error: data.error?.message || 'Groq request failed.' });
    res.json({ reply: data.choices?.[0]?.message?.content || 'Yanıt alınamadı.' });
  } catch (_error) { res.status(500).json({ error: 'Chat request failed.' }); }
});

app.listen(PORT, () => console.log(`Yusuf AI API listening on ${PORT}`));
