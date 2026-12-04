import express from 'express';
import helmet from 'helmet';
import cors from 'cors';

const app = express();
const port = Number(process.env.PORT || 10000);

app.disable('x-powered-by');
app.use(helmet());
app.use(express.json({ limit: '32kb' }));
app.use(cors({ origin: process.env.WEB_ORIGIN || false }));

app.get('/health', (_request, response) => {
  response.json({ service: 'webvex-api', status: 'ok' });
});

app.get('/api/v1', (_request, response) => {
  response.json({ name: 'Webvex API', version: '0.1.0', status: 'scaffold' });
});

app.listen(port, '0.0.0.0', () => {
  console.log(`Webvex API listening on ${port}`);
});
