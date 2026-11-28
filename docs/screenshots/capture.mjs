// Captures the README screenshots from the running docker compose stack (see .github/workflows/screenshots.yml).
import { readFile } from 'node:fs/promises';
import { chromium } from 'playwright';

const BASE = 'http://localhost:8081';
const browser = await chromium.launch();
const page = await browser.newPage({ viewport: { width: 1440, height: 900 }, locale: 'es-ES', timezoneId: 'Europe/Madrid' });

await page.goto(`${BASE}/login`);
await page.fill('input[name=email]', 'recepcion@garagedesk.dev');
await page.fill('input[name=password]', 'garagedesk');
await page.click('button[type=submit]');
await page.waitForURL(`${BASE}/`);
await page.waitForSelector('.kpi');
await page.screenshot({ path: 'dashboard.png' });

await page.goto(`${BASE}/appointments`);
await page.waitForSelector('h2');
await page.screenshot({ path: 'appointments.png' });

// Delivery-note intake with the offline parser and the bundled sample albarán.
await page.goto(`${BASE}/delivery-notes`);
await page.waitForSelector('textarea');
const sample = await readFile('../../backend/src/test/resources/samples/albaran-recambios-la-mancha.txt', 'utf8');
await page.fill('textarea', sample);
await page.click('text=Read delivery note');
await page.waitForSelector('app-delivery-note-review');
await page.screenshot({ path: 'delivery-note-review.png', fullPage: true });

await page.goto(`${BASE}/invoices`);
await page.waitForSelector('tbody tr');
await page.click('tbody tr.clickable');
await page.waitForSelector('text=Taxable base');
await page.screenshot({ path: 'invoice.png' });

await browser.close();
