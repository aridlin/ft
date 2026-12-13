// Run with the local ft_builds --web demo. Requires Playwright.
const assert = require('node:assert/strict');
const { chromium } = require(process.env.PLAYWRIGHT_MODULE || 'playwright');

(async () => {
    const browser = await chromium.launch({executablePath: process.env.CHROME_BIN, headless: true});
    try {
        const page = await browser.newPage({viewport: {width: 1160, height: 910}, colorScheme: 'light'});
        page.setDefaultTimeout(5000);
        const errors = [];
        page.on('pageerror', err => errors.push(err.message));
        await page.goto('http://127.0.0.1:18765');
        const icon = await page.locator('link[rel=icon]').getAttribute('href');
        assert.match(await (await page.request.get(new URL(icon, page.url()).href)).text(), /<svg/);
        await page.screenshot({path: 'build/builds-web.png', fullPage: true});
        const button = name => page.getByRole('button', {name, exact: true});
        await button('Seconds').click();
        await page.locator('th[aria-sort="ascending"]').waitFor();
        assert.equal(await page.locator('tbody tr:first-child td:last-child').innerText(), '5');
        assert.equal(await page.evaluate(() => document.activeElement.innerText), 'Seconds');
        await button('Next').click();
        await page.getByText('9–12 / 12').waitFor();
        await page.locator('tbody tr:last-child td:nth-child(3)').click();
        assert.match(await page.locator('tbody tr[aria-current]').innerText(), /Mobile.*147/);
        const input = page.getByRole('textbox').first();
        await input.fill('linux');
        await page.waitForFunction(() => document.querySelectorAll('tbody tr').length === 6);
        await input.fill('<blank>');
        await page.getByText('No matches').waitFor();
        await input.fill('');
        await page.getByText('1–8 / 12').waitFor();
        await page.emulateMedia({colorScheme:'dark'});
        await page.setViewportSize({width:390,height:845});
        assert(await page.evaluate(() => document.documentElement.scrollWidth === innerWidth));
        const grid = page.locator('[data-ft-grid]');
        const offset = await grid.evaluate(el => { el.scrollLeft = el.scrollWidth; return el.scrollLeft; });
        assert(offset > 0);
        await button('Seconds').click();
        await page.locator('th[aria-sort="descending"]').waitFor();
        assert.equal(await grid.evaluate(el => el.scrollLeft), offset);
        await page.screenshot({path: 'build/builds-mobile.png', fullPage:true});
        assert.deepEqual(errors, []);
        console.log('Build monitor web checks passed.');
    } finally { await browser.close(); }
})().catch(err => { console.error(err); process.exitCode = 1; });
