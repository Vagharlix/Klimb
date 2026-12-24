import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import { test } from 'node:test';
import { SECTIONS, decide, missingSections } from './issue-check.mjs';

const complete = SECTIONS.map((title) => `### ${title}\n\nSomething useful`).join('\n\n');
const issue = (over = {}) => ({ author_association: 'NONE', state: 'open', body: complete, ...over });

test('accepts an issue with every section filled in', () => {
  assert.deepEqual(missingSections(complete), []);
  assert.equal(decide(issue()), null);
});

test('names the sections that are absent, empty or left without a response', () => {
  assert.deepEqual(missingSections(null), SECTIONS);
  const body = complete.replace('### Debug log\n\nSomething useful', '### Debug log\n\n_No response_').replace('### Why is it a problem?\n\nSomething useful', '### Why is it a problem?\n<!-- hint -->');
  assert.deepEqual(missingSections(body), ['Debug log', 'Why is it a problem?']);
});

test('closes an incomplete issue, except from the owner and collaborators', () => {
  assert.equal(decide(issue({ body: 'It does not work' })), 'close');
  for (const author_association of ['OWNER', 'MEMBER', 'COLLABORATOR']) assert.equal(decide(issue({ body: '', author_association })), null);
});

test('reopens a completed issue only if the bot had closed it', () => {
  assert.equal(decide(issue({ state: 'closed', closed_by: { login: 'github-actions[bot]' } })), 'reopen');
  assert.equal(decide(issue({ state: 'closed', closed_by: { login: 'player' } })), null);
});

test('checks the same sections as the issue template', () => {
  const template = readFileSync(new URL('../ISSUE_TEMPLATE/issue.yml', import.meta.url), 'utf8');
  assert.deepEqual([...template.matchAll(/^ {6}label: (.+)$/gm)].map((m) => m[1]), SECTIONS);
});
