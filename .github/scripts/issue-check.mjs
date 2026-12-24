// Ferme une issue à qui il manque une partie du modèle, et la rouvre quand son auteur l'a complétée.
import { readFileSync } from 'node:fs';
import { fileURLToPath } from 'node:url';

export const SECTIONS = ['What is your problem?', 'Debug log', 'Why is it a problem?', 'What is your ideal solution?'];
const TRUSTED = ['OWNER', 'MEMBER', 'COLLABORATOR'];
const BOT = 'github-actions[bot]';

/** Les parties absentes ou vides. GitHub écrit « _No response_ » pour un champ laissé vide. */
export function missingSections(body) {
  const parts = new Map(
    `\n${body ?? ''}`.split(/\n#{2,3} +/).slice(1).map((part) => {
      const [title, ...content] = part.split('\n');
      return [title.trim(), content.join('\n').replace(/<!--[\s\S]*?-->/g, '').trim()];
    }),
  );
  return SECTIONS.filter((title) => ['', '_No response_'].includes(parts.get(title) ?? ''));
}

/** Ce qu'il faut faire de l'issue : 'close', 'reopen' ou rien. */
export function decide(issue) {
  if (TRUSTED.includes(issue.author_association)) return null;
  const incomplete = missingSections(issue.body).length > 0;
  if (issue.state === 'open') return incomplete ? 'close' : null;
  return !incomplete && issue.closed_by?.login === BOT ? 'reopen' : null;
}

async function api(url, method, body) {
  const response = await fetch(url, {
    method,
    headers: { authorization: `Bearer ${process.env.GITHUB_TOKEN}`, accept: 'application/vnd.github+json' },
    body: body && JSON.stringify(body),
  });
  if (!response.ok) throw new Error(`${method} ${url}: ${response.status}`);
  return response.json();
}

if (process.argv[1] === fileURLToPath(import.meta.url)) {
  const { url } = JSON.parse(readFileSync(process.env.GITHUB_EVENT_PATH, 'utf8')).issue;
  const issue = await api(url, 'GET');
  const action = decide(issue);
  if (action === 'close') {
    const missing = missingSections(issue.body).map((title) => `- ${title}`).join('\n');
    await api(`${url}/comments`, 'POST', {
      body: `Thanks for the report. These parts of the template are missing, so it can't be worked on yet:\n\n${missing}\n\nEdit your first message to fill them in: the issue reopens by itself.`,
    });
    await api(url, 'PATCH', { state: 'closed', state_reason: 'not_planned' });
  }
  if (action === 'reopen') await api(url, 'PATCH', { state: 'open' });
  console.log(`issue ${issue.number}: ${action ?? 'nothing to do'}`);
}
