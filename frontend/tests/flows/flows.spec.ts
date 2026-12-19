import { test, expect } from "@playwright/test";

test("choose a number, connect canvas steps, save, activate and pause a bot", async ({
  page,
}) => {
  await page.setViewportSize({ width: 1440, height: 1000 });
  const errors: string[] = [];
  page.on("pageerror", (e) => errors.push(e.message));
  page.on("console", (m) => {
    if (m.text().includes("not initialized")) errors.push(m.text());
  });
  const email = process.env.SIGNUP_TEST_EMAIL!;
  await page.goto("/signup");
  await page.getByLabel("Full name", { exact: true }).fill("Bot tester");
  await page.locator("#email").fill(email);
  await page.locator("#password").fill("Browser-only-password!24");
  await page.locator("#confirmPassword").fill("Browser-only-password!24");
  await page.locator('button[type="submit"]').click();
  await expect(page.getByRole("status")).toContainText(
    "Your account has been created",
  );
  await page.goto("/login");
  await page.locator("#email").fill(email);
  await page.locator("#password").fill("Browser-only-password!24");
  await page.locator('button[type="submit"]').click();
  await expect(page).toHaveURL(/\/dashboard$/);
  const csrf = await (await page.request.get("/api/auth/csrf")).json();
  const created = await page.request.post(
    "/api/workspace/channels/whatsapp/manual",
    {
      headers: {
        [csrf.headerName]: csrf.token,
        Origin: "http://127.0.0.1:3016",
      },
      data: {
        name: "Support number",
        phoneNumberId: "456",
        wabaId: "789",
        accessToken: "browser-fake-token",
      },
    },
  );
  expect(created.status()).toBe(201);
  await page.getByRole("link", { name: "Automation", exact: true }).click();
  await expect(
    page.getByRole("heading", { name: "Bots", exact: true }),
  ).toBeVisible();
  await page.getByRole("button", { name: "New bot", exact: true }).click();
  const dialog = page.getByRole("dialog");
  await expect(
    dialog.getByRole("heading", { name: "Where should it answer?" }),
  ).toBeVisible();
  await dialog.getByRole("button", { name: /WhatsApp Conversations/ }).click();
  await dialog.getByLabel("Bot name", { exact: true }).fill("Welcome bot");
  await dialog.getByRole("checkbox").check();
  await dialog.getByRole("button", { name: "Create bot", exact: true }).click();
  await expect(page).toHaveURL(/\/automations\/flows\/[a-f0-9-]+$/);
  await expect(page.getByLabel("Step palette", { exact: true })).toBeVisible();
  await page
    .getByRole("button", { name: "Step settings", exact: true })
    .click();
  await expect(
    page.getByRole("complementary", { name: "Step settings", exact: true }),
  ).toBeHidden();
  await page
    .getByRole("button", { name: "Step settings", exact: true })
    .click();
  await page
    .getByRole("button", { name: "Add a description", exact: true })
    .click();
  const description = page.getByRole("dialog");
  await description
    .getByLabel("Description", { exact: true })
    .fill("Customer welcome flow");
  await description.getByRole("button", { name: "Done", exact: true }).click();
  await expect(
    page.getByRole("button", { name: "Edit description", exact: true }),
  ).toBeVisible();
  await page.getByLabel("Keywords", { exact: true }).fill("hello, hi");
  await page.getByRole("button", { name: "Undo", exact: true }).click();
  await expect(page.getByLabel("Keywords", { exact: true })).toHaveValue("");
  await page.getByRole("button", { name: "Redo", exact: true }).click();
  await expect(page.getByLabel("Keywords", { exact: true })).toHaveValue(
    "hello, hi",
  );
  await page.locator('.react-flow__node[data-id="message_1"]').click();
  await page
    .getByLabel("Message text", { exact: true })
    .fill("Hi, how can I help you?");
  await page.getByRole("button", { name: "Send message", exact: true }).click();
  await expect(
    page.getByRole("complementary", { name: "Step settings", exact: true }),
  ).toContainText("Nothing leads to this step.");
  await expect(
    page.getByRole("complementary", { name: "Step settings", exact: true }),
  ).toContainText("Write the message.");
  await page.getByRole("button", { name: /steps? to check/ }).click();
  await expect(
    page.getByRole("region", { name: "Steps to check", exact: true }),
  ).toBeVisible();
  await page.screenshot({
    path: "../.cache/send-message-settings.png",
    animations: "disabled",
  });
  await page
    .getByLabel("Message text", { exact: true })
    .fill("Thank you for reaching out.");
  await page.getByRole("button", { name: "Undo", exact: true }).click();
  await expect(page.getByLabel("Message text", { exact: true })).toHaveValue(
    "",
  );
  await page.getByRole("button", { name: "Redo", exact: true }).click();
  await expect(page.getByLabel("Message text", { exact: true })).toHaveValue(
    "Thank you for reaching out.",
  );
  const second = page
    .locator(".react-flow__node")
    .filter({ hasText: "Thank you for reaching out." });
  const secondId = (await second.getAttribute("data-id"))!;
  async function connect(source: string, target: string) {
    const from = page.locator(
      `.react-flow__node[data-id="${source}"] .react-flow__handle.source`,
    );
    const to = page.locator(
      `.react-flow__node[data-id="${target}"] .react-flow__handle.target`,
    );
    await from.dragTo(to);
  }
  await connect("message_1", secondId);
  await connect(secondId, "end");
  await expect(
    page.locator(`.react-flow__edge[data-id="message_1->${secondId}"]`),
  ).toHaveCount(1);
  const firstNode = page.locator('.react-flow__node[data-id="message_1"]');
  const box = await firstNode.boundingBox();
  await page.mouse.move(box!.x + 50, box!.y + 20);
  await page.mouse.down();
  await page.mouse.move(box!.x + 80, box!.y + 60, { steps: 8 });
  await page.mouse.up();
  await expect
    .poll(async () => {
      const moved = await firstNode.boundingBox();
      return Math.abs(moved!.y - box!.y);
    })
    .toBeGreaterThan(15);
  await page.getByRole("button", { name: "Tidy up", exact: true }).click();
  await page.getByRole("button", { name: "Undo", exact: true }).click();
  await page.getByRole("button", { name: "Redo", exact: true }).click();
  await page.getByRole("button", { name: "Fit view", exact: true }).click();
  await page.getByRole("button", { name: "Save draft", exact: true }).click();
  await expect(page.getByRole("status")).toHaveText("Draft saved.");
  await page.reload();
  await expect(page.locator(".react-flow__node")).toHaveCount(4);
  await expect(
    page.locator(`.react-flow__edge[data-id="message_1->${secondId}"]`),
  ).toHaveCount(1);
  await page.getByRole("button", { name: "Activate bot", exact: true }).click();
  await expect(page.getByRole("status")).toContainText("Bot active");
  await expect(
    page.getByRole("button", { name: "Save draft", exact: true }),
  ).toBeDisabled();
  await page.screenshot({
    path: "../.cache/bot-canvas-desktop.png",
    fullPage: true,
  });
  await page.getByRole("button", { name: "Pause bot", exact: true }).click();
  await expect(page.getByRole("status")).toContainText("Bot paused");
  await page.setViewportSize({ width: 390, height: 844 });
  await page.getByRole("button", { name: "Fit view", exact: true }).click();
  expect(
    await page
      .locator("#workspace-main")
      .evaluate((el) => el.scrollWidth <= el.clientWidth),
  ).toBe(true);
  await page.locator("#workspace-main").evaluate((el) => el.scrollTo(0, 0));
  await page.screenshot({ path: "../.cache/bot-canvas-mobile.png" });
  await page.getByRole("link", { name: "All bots", exact: true }).click();
  await expect(page).toHaveURL(/\/automations$/);
  await expect(page.getByRole("article")).toContainText("Support number");
  await expect(page.getByRole("article")).toContainText("Inactive");
  await page.setViewportSize({ width: 1440, height: 1000 });
  await page.screenshot({
    path: "../.cache/bot-list-desktop.png",
    fullPage: true,
  });
  expect(errors).toEqual([]);
});

test("contact fields, per-contact values and media editor work together", async ({
  page,
}) => {
  test.setTimeout(120000);
  await page.setViewportSize({ width: 1440, height: 1000 });
  const errors: string[] = [];
  page.on("pageerror", (e) => errors.push(e.message));
  const email = "media-" + process.env.SIGNUP_TEST_EMAIL!;
  await page.goto("/signup");
  await page.getByLabel("Full name", { exact: true }).fill("Media owner");
  await page.locator("#email").fill(email);
  await page.locator("#password").fill("Browser-only-password!24");
  await page.locator("#confirmPassword").fill("Browser-only-password!24");
  await page.locator('button[type="submit"]').click();
  await expect(page.getByRole("status")).toContainText(
    "Your account has been created",
  );
  await page.goto("/login");
  await page.locator("#email").fill(email);
  await page.locator("#password").fill("Browser-only-password!24");
  await page.locator('button[type="submit"]').click();
  await expect(page).toHaveURL(/\/dashboard$/);
  await page.goto("/settings?tab=contact-fields");
  await expect(
    page.getByRole("heading", { name: "Contact fields", exact: true }),
  ).toBeVisible();
  for (const [name, type] of [
    ["Receipt URL", "text"],
    ["Order number", "number"],
    ["Renewal date", "date"],
    ["Plan", "dropdown"],
  ]) {
    await page
      .getByRole("button", { name: "Add custom field", exact: true })
      .click();
    const dialog = page.getByRole("dialog");
    await dialog.getByLabel("Field name", { exact: true }).fill(name);
    await dialog.getByLabel("Field type", { exact: true }).selectOption(type);
    if (type === "dropdown")
      await dialog
        .getByLabel("Dropdown options", { exact: true })
        .fill("Basic\nPro");
    await dialog
      .getByRole("button", { name: "Create field", exact: true })
      .click();
    await expect(dialog).toBeHidden();
  }
  await page.screenshot({
    path: "../.cache/contact-fields-desktop.png",
    animations: "disabled",
  });
  await page.goto("/subscribers");
  await page.getByRole("button", { name: "Add contact", exact: true }).click();
  const contact = page.getByRole("dialog");
  await contact.getByLabel("First name", { exact: true }).fill("Maya");
  await contact.getByLabel("Last name", { exact: true }).fill("Ali");
  await contact
    .getByLabel("Phone number", { exact: true })
    .fill("923001234567");
  await contact
    .getByLabel("Receipt URL", { exact: true })
    .fill("https://example.com/receipt.png");
  await contact.getByLabel("Order number", { exact: true }).fill("1234");
  await contact.getByLabel("Renewal date", { exact: true }).fill("2026-12-01");
  await contact.getByLabel("Plan", { exact: true }).selectOption("Pro");
  await contact
    .getByRole("button", { name: "Save contact", exact: true })
    .click();
  await expect(contact).toBeHidden();
  await expect(page.getByRole("table")).toContainText("Maya Ali");
  const csrf = await (await page.request.get("/api/auth/csrf")).json();
  const result = await page.request.post(
    "/api/workspace/channels/whatsapp/manual",
    {
      headers: {
        [csrf.headerName]: csrf.token,
        Origin: "http://127.0.0.1:3016",
      },
      data: {
        name: "Media number",
        phoneNumberId: "567",
        wabaId: "789",
        accessToken: "browser-fake-token",
      },
    },
  );
  expect(result.status()).toBe(201);
  await page.goto("/automations");
  await page.getByRole("button", { name: "New bot", exact: true }).click();
  const wizard = page.getByRole("dialog");
  await wizard.getByRole("button", { name: /WhatsApp Conversations/ }).click();
  await wizard.getByLabel("Bot name", { exact: true }).fill("Media reply");
  await wizard.getByRole("checkbox").check();
  await wizard.getByRole("button", { name: "Create bot", exact: true }).click();
  await page.getByLabel("Keywords", { exact: true }).fill("receipt");
  await page.getByRole("button", { name: "Send media", exact: true }).click();
  const mediaNode = page
    .locator(".react-flow__node")
    .filter({ hasText: "Send media" });
  const mediaId = (await mediaNode.getAttribute("data-id"))!;
  const inspector = page.getByRole("complementary", {
    name: "Step settings",
    exact: true,
  });
  await expect(inspector).toContainText("An image, video, audio or file");
  for (const type of ["video", "audio", "document", "image"]) {
    await page.getByLabel("Media type", { exact: true }).selectOption(type);
    if (type === "audio")
      await expect(
        page.getByLabel("Caption (optional)", { exact: true }),
      ).toBeHidden();
    else
      await expect(
        page.getByLabel("Caption (optional)", { exact: true }),
      ).toBeVisible();
  }
  await page.getByLabel("Upload media file", { exact: true }).setInputFiles({
    name: "receipt.png",
    mimeType: "image/png",
    buffer: Buffer.from(
      "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8/x8AAwMCAO+aVxQAAAAASUVORK5CYII=",
      "base64",
    ),
  });
  await expect(inspector).toContainText("receipt.png");
  await expect(
    page.getByRole("button", { name: "Gallery", exact: true }),
  ).toBeEnabled();
  await page.getByRole("button", { name: "Gallery", exact: true }).click();
  await page
    .getByRole("dialog")
    .getByRole("button", { name: /receipt.png/ })
    .click();
  await page
    .getByRole("button", { name: "Remove selected media", exact: true })
    .click();
  await page
    .getByRole("button", { name: "Insert a value into file URL", exact: true })
    .click();
  await page
    .getByRole("textbox", { name: "Search values", exact: true })
    .fill("receipt");
  await page.getByRole("button", { name: /Receipt URL/ }).click();
  await expect(page.getByLabel("File URL", { exact: true })).toHaveValue(
    "{{custom.receipt_url}}",
  );
  await page
    .getByRole("button", { name: "Insert a value into caption", exact: true })
    .click();
  await page
    .getByRole("textbox", { name: "Search values", exact: true })
    .fill("full name");
  await page.getByRole("button", { name: /Full name/ }).click();
  await expect(
    page.getByLabel("Caption (optional)", { exact: true }),
  ).toHaveValue("{{contact.full_name}}");
  await page.locator('.react-flow__node[data-id="message_1"]').click();
  await page.getByRole("button", { name: "Delete step", exact: true }).click();
  await page.getByLabel("First step", { exact: true }).selectOption(mediaId);
  await mediaNode.click();
  await page.getByLabel("Then", { exact: true }).selectOption("end");
  await page.getByRole("button", { name: "Save draft", exact: true }).click();
  await expect(page.getByRole("status")).toHaveText("Draft saved.");
  await page.reload();
  await mediaNode.click();
  await expect(page.getByLabel("File URL", { exact: true })).toHaveValue(
    "{{custom.receipt_url}}",
  );
  await page.screenshot({
    path: "../.cache/send-media-desktop.png",
    animations: "disabled",
  });
  await page.getByRole("button", { name: "Activate bot", exact: true }).click();
  await expect(page.getByRole("status")).toContainText("Bot active");
  expect(errors).toEqual([]);
});

test("link button saves custom footer values and previews one URL button", async ({
  page,
}) => {
  test.setTimeout(120000);
  await page.setViewportSize({ width: 1440, height: 1000 });
  const errors: string[] = [];
  page.on("pageerror", (error) => errors.push(error.message));
  const email = "link-" + process.env.SIGNUP_TEST_EMAIL!;
  await page.goto("/signup");
  await page.getByLabel("Full name", { exact: true }).fill("Link owner");
  await page.locator("#email").fill(email);
  await page.locator("#password").fill("Browser-only-password!24");
  await page.locator("#confirmPassword").fill("Browser-only-password!24");
  await page.locator('button[type="submit"]').click();
  await expect(page.getByRole("status")).toContainText(
    "Your account has been created",
  );
  await page.goto("/login");
  await page.locator("#email").fill(email);
  await page.locator("#password").fill("Browser-only-password!24");
  await page.locator('button[type="submit"]').click();
  await expect(page).toHaveURL(/\/dashboard$/);
  const csrf = await (await page.request.get("/api/auth/csrf")).json(),
    headers = {
      [csrf.headerName]: csrf.token,
      Origin: "http://127.0.0.1:3016",
    };
  expect(
    (
      await page.request.post("/api/workspace/contact-fields", {
        headers,
        data: {
          name: "Link footer",
          key: "link_footer",
          type: "text",
          description: "Footer for this contact",
          options: [],
        },
      })
    ).status(),
  ).toBe(201);
  expect(
    (
      await page.request.post("/api/workspace/channels/whatsapp/manual", {
        headers,
        data: {
          name: "Link number",
          phoneNumberId: "678",
          wabaId: "789",
          accessToken: "browser-fake-token",
        },
      })
    ).status(),
  ).toBe(201);
  await page.goto("/automations");
  await page.getByRole("button", { name: "New bot", exact: true }).click();
  const wizard = page.getByRole("dialog");
  await wizard.getByRole("button", { name: /WhatsApp Conversations/ }).click();
  await wizard.getByLabel("Bot name", { exact: true }).fill("Shop link");
  await wizard.getByRole("checkbox").check();
  await wizard.getByRole("button", { name: "Create bot", exact: true }).click();
  await page.getByLabel("Keywords", { exact: true }).fill("shop");
  await page.getByRole("button", { name: "Link button", exact: true }).click();
  await expect(
    page.getByRole("complementary", { name: "Step settings", exact: true }),
  ).toContainText("A message with one link button");
  await page.getByLabel("Message", { exact: true }).fill("Check out our site:");
  await page.getByLabel("Button text", { exact: true }).fill("Visit shop");
  await page
    .getByLabel("Link URL", { exact: true })
    .fill("https://example.com/shop");
  await page
    .getByRole("button", { name: "Insert a value into footer", exact: true })
    .click();
  await page
    .getByRole("textbox", { name: "Search values", exact: true })
    .fill("link footer");
  await page.getByRole("button", { name: /Link footer/ }).click();
  await expect(
    page.getByLabel("Footer (optional)", { exact: true }),
  ).toHaveValue("{{custom.link_footer}}");
  const linkNode = page
      .locator(".react-flow__node")
      .filter({ hasText: "Link button" }),
    key = (await linkNode.getAttribute("data-id"))!;
  await expect(linkNode).toContainText("Visit shop");
  await page.getByLabel("Then", { exact: true }).selectOption("end");
  await page.locator('.react-flow__node[data-id="message_1"]').click();
  await page.getByRole("button", { name: "Delete step", exact: true }).click();
  await page.getByLabel("First step", { exact: true }).selectOption(key);
  await page.getByRole("button", { name: "Save draft", exact: true }).click();
  await expect(page.getByRole("status")).toHaveText("Draft saved.");
  await page.reload();
  await linkNode.click();
  await expect(page.getByLabel("Message", { exact: true })).toHaveValue(
    "Check out our site:",
  );
  await expect(page.getByLabel("Button text", { exact: true })).toHaveValue(
    "Visit shop",
  );
  await expect(page.getByLabel("Link URL", { exact: true })).toHaveValue(
    "https://example.com/shop",
  );
  await expect(
    page.getByLabel("Footer (optional)", { exact: true }),
  ).toHaveValue("{{custom.link_footer}}");
  await page.screenshot({
    path: "../.cache/link-button-desktop.png",
    animations: "disabled",
  });
  await page.getByRole("button", { name: "Activate bot", exact: true }).click();
  await expect(page.getByRole("status")).toContainText("Bot active");
  await expect(page.getByLabel("Message", { exact: true })).toBeDisabled();
  await page.setViewportSize({ width: 390, height: 844 });
  expect(
    await page
      .locator("#workspace-main")
      .evaluate((el) => el.scrollWidth <= el.clientWidth),
  ).toBe(true);
  expect(errors).toEqual([]);
});

test("question editor configures choices, custom field and later answer variable", async ({
  page,
}) => {
  test.setTimeout(120000);
  await page.setViewportSize({ width: 1440, height: 1000 });
  const errors: string[] = [];
  page.on("pageerror", (e) => errors.push(e.message));
  const email = "question-" + process.env.SIGNUP_TEST_EMAIL!;
  await page.goto("/signup");
  await page.getByLabel("Full name", { exact: true }).fill("Question owner");
  await page.locator("#email").fill(email);
  await page.locator("#password").fill("Browser-only-password!24");
  await page.locator("#confirmPassword").fill("Browser-only-password!24");
  await page.locator('button[type="submit"]').click();
  await expect(page.getByRole("status")).toContainText(
    "Your account has been created",
  );
  await page.goto("/login");
  await page.locator("#email").fill(email);
  await page.locator("#password").fill("Browser-only-password!24");
  await page.locator('button[type="submit"]').click();
  await expect(page).toHaveURL(/\/dashboard$/);
  const csrf = await (await page.request.get("/api/auth/csrf")).json(),
    headers = {
      [csrf.headerName]: csrf.token,
      Origin: "http://127.0.0.1:3016",
    };
  expect(
    (
      await page.request.post("/api/workspace/contact-fields", {
        headers,
        data: {
          name: "Customer answer",
          key: "customer_answer",
          type: "text",
          description: "Question answer",
          options: [],
        },
      })
    ).status(),
  ).toBe(201);
  expect(
    (
      await page.request.post("/api/workspace/channels/whatsapp/manual", {
        headers,
        data: {
          name: "Question number",
          phoneNumberId: "679",
          wabaId: "789",
          accessToken: "browser-fake-token",
        },
      })
    ).status(),
  ).toBe(201);
  await page.goto("/automations");
  await page.getByRole("button", { name: "New bot", exact: true }).click();
  const wizard = page.getByRole("dialog");
  await wizard.getByRole("button", { name: /WhatsApp Conversations/ }).click();
  await wizard.getByLabel("Bot name", { exact: true }).fill("Ask customer");
  await wizard.getByRole("checkbox").check();
  await wizard.getByRole("button", { name: "Create bot", exact: true }).click();
  await page.getByLabel("Keywords", { exact: true }).fill("question");
  await page
    .getByRole("button", { name: "Ask a question", exact: true })
    .click();
  await expect(
    page.getByRole("complementary", { name: "Step settings", exact: true }),
  ).toContainText("Waits for a typed answer and saves it");
  await page
    .getByLabel("Question to ask", { exact: true })
    .fill("Would you like help?");
  await page
    .getByLabel("Expected answer", { exact: true })
    .selectOption("choice");
  await page.getByLabel("Option 1", { exact: true }).fill("Yes");
  await page.getByRole("button", { name: "Add option", exact: true }).click();
  await page.getByLabel("Option 2", { exact: true }).fill("No");
  await page
    .getByLabel("Save the answer to a variable", { exact: true })
    .fill("help_choice");
  await page
    .getByLabel("Search custom fields", { exact: true })
    .fill("customer");
  await page
    .getByLabel("Also save to a custom field (optional)", { exact: true })
    .selectOption("customer_answer");
  await page
    .getByLabel("Let the customer skip this option", { exact: true })
    .check();
  await page
    .getByLabel("Reply if the answer is invalid", { exact: true })
    .fill("Please choose Yes or No.");
  await page.getByLabel("Answered", { exact: true }).selectOption("message_1");
  const card = page
      .locator(".react-flow__node")
      .filter({ hasText: "Ask a question" }),
    key = (await card.getAttribute("data-id"))!;
  await page.locator('.react-flow__node[data-id="start"]').click();
  await page.getByLabel("First step", { exact: true }).selectOption(key);
  await page.locator('.react-flow__node[data-id="message_1"]').click();
  await page
    .getByRole("button", { name: "Insert a value into message", exact: true })
    .click();
  await page
    .getByRole("textbox", { name: "Search values", exact: true })
    .fill("help_choice");
  await page.getByRole("button", { name: /help_choice/ }).click();
  await expect(page.getByLabel("Message text", { exact: true })).toHaveValue(
    "{{flow.help_choice}}",
  );
  await page.getByRole("button", { name: "Save draft", exact: true }).click();
  await expect(page.getByRole("status")).toHaveText("Draft saved.");
  await page.reload();
  await card.click();
  await expect(page.getByLabel("Option 2", { exact: true })).toHaveValue("No");
  await expect(
    page.getByLabel("Also save to a custom field (optional)", { exact: true }),
  ).toHaveValue("customer_answer");
  await expect(
    page.getByLabel("Let the customer skip this option", { exact: true }),
  ).toBeChecked();
  await page.screenshot({
    path: "../.cache/ask-question-desktop.png",
    animations: "disabled",
  });
  await page.getByRole("button", { name: "Activate bot", exact: true }).click();
  await expect(page.getByRole("status")).toContainText("Bot active");
  await expect(
    page.getByLabel("Question to ask", { exact: true }),
  ).toBeDisabled();
  await page.setViewportSize({ width: 390, height: 844 });
  expect(
    await page
      .locator("#workspace-main")
      .evaluate((el) => el.scrollWidth <= el.clientWidth),
  ).toBe(true);
  expect(errors).toEqual([]);
});

test("ask with buttons configures media, footer and distinct option paths",async({page})=>{
 test.setTimeout(120000);await page.setViewportSize({width:1440,height:1000});const errors:string[]=[];page.on("pageerror",e=>errors.push(e.message));const email="buttons-"+process.env.SIGNUP_TEST_EMAIL!;
 await page.goto("/signup");await page.getByLabel("Full name",{exact:true}).fill("Buttons owner");await page.locator("#email").fill(email);await page.locator("#password").fill("Browser-only-password!24");await page.locator("#confirmPassword").fill("Browser-only-password!24");await page.locator('button[type="submit"]').click();await expect(page.getByRole("status")).toContainText("Your account has been created");await page.goto("/login");await page.locator("#email").fill(email);await page.locator("#password").fill("Browser-only-password!24");await page.locator('button[type="submit"]').click();await expect(page).toHaveURL(/\/dashboard$/);
 const csrf=await(await page.request.get("/api/auth/csrf")).json(),headers={[csrf.headerName]:csrf.token,Origin:"http://127.0.0.1:3016"};expect((await page.request.post("/api/workspace/channels/whatsapp/manual",{headers,data:{name:"Buttons number",phoneNumberId:"680",wabaId:"789",accessToken:"browser-fake-token"}})).status()).toBe(201);
 await page.goto("/automations");await page.getByRole("button",{name:"New bot",exact:true}).click();const wizard=page.getByRole("dialog");await wizard.getByRole("button",{name:/WhatsApp Conversations/}).click();await wizard.getByLabel("Bot name",{exact:true}).fill("Choose a department");await wizard.getByRole("checkbox").check();await wizard.getByRole("button",{name:"Create bot",exact:true}).click();await page.getByLabel("Keywords",{exact:true}).fill("department");await page.locator('.react-flow__node[data-id="message_1"]').click();await page.getByLabel("Message text",{exact:true}).fill("Other reply");
 const routes:string[]=[];for(const label of ["Sales reply","Support reply"]){await page.getByRole("button",{name:"Send message",exact:true}).click();routes.push((await page.locator(".react-flow__node.selected").getAttribute("data-id"))!);await page.getByLabel("Message text",{exact:true}).fill(label);await page.getByLabel("Then",{exact:true}).selectOption("end");}
 await page.getByRole("button",{name:"Ask with buttons",exact:true}).click();const card=page.locator(".react-flow__node").filter({hasText:"Ask with buttons"}),key=(await card.getAttribute("data-id"))!;await expect(page.getByRole("complementary",{name:"Step settings",exact:true})).toContainText("Up to 3 reply buttons");await page.getByLabel("Prompt",{exact:true}).fill("Pick a department:");await page.getByRole("button",{name:"Insert a value into buttons footer",exact:true}).click();await page.getByRole("textbox",{name:"Search values",exact:true}).fill("first name");await page.getByRole("button",{name:/First name/}).click();await expect(page.getByLabel("Footer (optional)",{exact:true})).toHaveValue("{{contact.first_name}}");
 await page.getByRole("button",{name:"Add a picture, video or document on top",exact:true}).click();await expect(page.getByLabel("Media type",{exact:true}).locator("option")).toHaveCount(3);await expect(page.getByLabel("Caption (optional)",{exact:true})).toHaveCount(0);for(const type of ["video","document","image"]){await page.getByLabel("Media type",{exact:true}).selectOption(type);}await page.getByLabel("File URL",{exact:true}).fill("https://example.com/banner.png");
 await page.getByLabel("Button 1 text",{exact:true}).fill("Sales");await page.getByRole("button",{name:"Add button",exact:true}).click();await page.getByLabel("Button 2 text",{exact:true}).fill("Support");await page.getByRole("button",{name:"Add button",exact:true}).click();await expect(page.getByRole("button",{name:"Add button",exact:true})).toBeDisabled();await page.getByRole("button",{name:"Remove button 3",exact:true}).click();await page.getByLabel("Next step for Sales",{exact:true}).selectOption(routes[0]);await page.getByLabel("Next step for Support",{exact:true}).selectOption(routes[1]);await page.getByLabel("No match / other",{exact:true}).selectOption("message_1");await page.getByRole("switch",{name:"Carry on without waiting",exact:true}).check();await expect(card.getByLabel("Connect button Sales from "+key,{exact:true})).toBeVisible();
 await page.locator('.react-flow__node[data-id="start"]').click();await page.getByLabel("First step",{exact:true}).selectOption(key);await page.getByRole("button",{name:"Tidy up",exact:true}).click();await page.getByRole("button",{name:"Save draft",exact:true}).click();await expect(page.getByRole("status")).toHaveText("Draft saved.");await page.reload();await card.click();await expect(page.getByLabel("Next step for Sales",{exact:true})).toHaveValue(routes[0]);await expect(page.getByLabel("Next step for Support",{exact:true})).toHaveValue(routes[1]);await expect(page.getByRole("switch",{name:"Carry on without waiting",exact:true})).toBeChecked();await expect(page.getByLabel("File URL",{exact:true})).toHaveValue("https://example.com/banner.png");await page.screenshot({path:"../.cache/ask-with-buttons-desktop.png",animations:"disabled"});await page.getByRole("button",{name:"Activate bot",exact:true}).click();await expect(page.getByRole("status")).toContainText("Bot active");await expect(page.getByLabel("Prompt",{exact:true})).toBeDisabled();await page.setViewportSize({width:390,height:844});expect(await page.locator("#workspace-main").evaluate(el=>el.scrollWidth<=el.clientWidth)).toBe(true);expect(errors).toEqual([]);
});
