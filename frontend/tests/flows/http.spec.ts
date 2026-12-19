import { test, expect } from "@playwright/test";
test("HTTP editor supports safe testing, response mappings and separate branches", async ({
  page,
}) => {
  test.setTimeout(180000);
  await page.context().grantPermissions(["clipboard-read", "clipboard-write"]);
  await page.setViewportSize({ width: 1440, height: 1000 });
  await page.goto("/signup");
  const email = `http-${process.env.SIGNUP_TEST_EMAIL}`;
  await page
    .getByLabel("Full name", { exact: true })
    .fill("HTTP editor tester");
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
  const headers = {
    [csrf.headerName]: csrf.token,
    Origin: "http://127.0.0.1:3016",
  };
  const channel = await page.request.post(
    "/api/workspace/channels/whatsapp/manual",
    {
      headers,
      data: {
        name: "HTTP test number",
        phoneNumberId: "915456",
        wabaId: "789",
        accessToken: "browser-fake-token",
      },
    },
  );
  expect(channel.status()).toBe(201);
  const channelBody = await channel.json();
  const created = await page.request.post("/api/workspace/flows", {
    headers,
    data: { name: "HTTP request bot", channelIds: [channelBody.id] },
  });
  expect(created.status()).toBe(201);
  const flow = await created.json();
  const field = await page.request.post("/api/workspace/contact-fields", {
    headers,
    data: {
      name: "HTTP coupon",
      key: "http_coupon",
      type: "text",
      description: "Controlled browser field",
      options: [],
    },
  });
  expect(field.status()).toBe(201);
  let revealCount = 0;
  await page.route("**/http-signing", (route) =>
    route.fulfill({
      json: { canManage: true, hasSecret: true, previousUntil: null },
    }),
  );
  await page.route("**/http-signing/reveal", (route) => {
    revealCount++;
    return route.fulfill({
      json: { secret: "whsec_fictional-browser-secret" },
    });
  });
  await page.route("**/http-signing/rotate", (route) =>
    route.fulfill({
      json: {
        canManage: true,
        hasSecret: true,
        previousUntil: "2099-01-01T00:00:00Z",
      },
    }),
  );
  await page.route("**/http-contacts?*", (route) => {
    const url = new URL(route.request().url());
    return route.fulfill({
      json: url.searchParams.get("cursor")
        ? {
            contacts: [
              {
                id: "contact-101",
                fullName: "Fictional 101",
                phone: "+15550100101",
              },
            ],
            nextCursor: null,
          }
        : {
            contacts: Array.from({ length: 100 }, (_, i) => ({
              id: "contact-" + i,
              fullName: "Fictional " + i,
              phone: "+15550100" + i,
            })),
            nextCursor: "page-2",
          },
    });
  });
  await page.goto(`/automations/flows/${flow.id}`);
  await page
    .getByRole("button", { name: "Send HTTP request", exact: true })
    .click();
  const settings = page.getByRole("complementary", {
    name: "Step settings",
    exact: true,
  });
  await expect(settings).toContainText("Calls another system");
  await settings
    .getByLabel("Address", { exact: true })
    .fill("https://example.com/controlled?api_key=fictional-query");
  await settings
    .getByRole("button", { name: "Add header", exact: true })
    .click();
  await settings.getByLabel("Header name 1").fill("X-Example");
  await settings.getByLabel("Header value 1").fill("fictional-value");
  await settings
    .getByRole("button", { name: "Custom JSON", exact: true })
    .click();
  await settings
    .getByLabel("Custom JSON body")
    .fill('{"name":"{{contact.first_name}}"}');
  await settings
    .getByRole("button", { name: "Add a value", exact: true })
    .click();
  await settings.getByLabel("Read response path 1").fill("coupon.code");
  await settings.getByLabel("Mapping name 1").fill("coupon");
  await settings
    .getByRole("button", { name: "Add a value", exact: true })
    .click();
  await settings.getByLabel("Read response path 2").fill("coupon.code");
  await settings.getByLabel("Save response to 2").selectOption("custom");
  await settings
    .getByLabel("Mapping custom field 2")
    .selectOption("http_coupon");
  await settings.getByLabel("Success next step").selectOption("end");
  await settings.getByLabel("Failure next step").selectOption("end");
  await expect(
    settings.getByLabel("Test contact", { exact: true }),
  ).toHaveValue("");
  await settings.getByText("Signed requests", { exact: true }).click();
  expect(revealCount).toBe(0);
  await settings.getByRole("button", { name: "Show", exact: true }).click();
  await expect(settings).toContainText("whsec_fictional-browser-secret");
  await settings.getByRole("button", { name: "Hide", exact: true }).click();
  await expect(settings).not.toContainText("whsec_fictional-browser-secret");
  await settings.getByRole("button", { name: "Copy", exact: true }).click();
  await expect.poll(() => revealCount).toBe(2);
  await settings
    .getByRole("button", { name: "Create a new secret", exact: true })
    .click();
  await expect(
    settings.getByRole("button", { name: "Create a new secret", exact: true }),
  ).toBeDisabled();
  await settings
    .getByRole("button", { name: "Load more subscribers", exact: true })
    .click();
  await settings
    .getByLabel("Test contact", { exact: true })
    .selectOption("contact-101");
  await settings
    .getByLabel("Search test contacts", { exact: true })
    .fill("another query");
  await expect(
    settings.getByLabel("Test contact", { exact: true }),
  ).toHaveValue("contact-101");
  await expect(settings).toContainText("real actions");
  await expect(settings).toContainText("never saved to the contact");
  await settings.getByLabel("Method", { exact: true }).selectOption("GET");
  await expect(settings.getByLabel("Custom JSON body")).toBeDisabled();
  await settings.getByLabel("Method", { exact: true }).selectOption("POST");
  // A controlled session response tests polling without making an external request.
  const call = {
    id: "controlled-ui-call",
    nodeKey: "",
    status: "pending",
    method: "POST",
    address: "example.com/controlled",
    test: true,
    attempts: 1,
    durationMs: null,
    httpStatus: null,
    error: null,
    createdAt: new Date().toISOString(),
    mappings: [{ path: "coupon.code", target: "variable", name: "coupon" }],
  };
  await page.route("**/http/test", (route) => route.fulfill({ json: call }));
  await page.route("**/http/calls/controlled-ui-call", (route) =>
    route.fulfill({
      json: {
        ...call,
        status: "success",
        httpStatus: 200,
        durationMs: 12,
        preview: { coupon: "FICTIONAL-COUPON" },
      },
    }),
  );
  await settings
    .getByRole("button", { name: "Send a test request", exact: true })
    .click();
  await expect(
    settings.getByRole("button", {
      name: "Sending test request...",
      exact: true,
    }),
  ).toBeDisabled();
  await expect(settings).toContainText("FICTIONAL-COUPON");
  await expect(settings).toContainText("HTTP 200");
  await settings
    .getByText("Signed requests", { exact: true })
    .evaluate((el) => el.scrollIntoView({ block: "start" }));
  await page.screenshot({
    path: "../.cache/http-request-response-signing-test.png",
    animations: "disabled",
  });

  const httpKey = (await page
    .locator(".react-flow__node.selected")
    .getAttribute("data-id"))!;
  await page.locator('.react-flow__node[data-id="start"]').click();
  await page.getByLabel("Keywords", { exact: true }).fill("http-check");
  await page.getByLabel("First step", { exact: true }).selectOption(httpKey);
  await page.locator('.react-flow__node[data-id="message_1"]').click();
  await page.getByLabel("Message text", { exact: true }).fill("Existing reply");
  await page.getByLabel("Then", { exact: true }).selectOption(httpKey);
  await page.locator('.react-flow__node[data-id="start"]').click();
  await page
    .getByLabel("First step", { exact: true })
    .selectOption("message_1");
  await page.getByRole("button", { name: "Save draft", exact: true }).click();
  await expect(page.getByRole("status")).toContainText("Draft saved");
  await page.reload();
  await page
    .locator(".react-flow__node")
    .filter({ hasText: "Send HTTP request" })
    .click();
  await expect(settings.getByLabel("Read response path 1")).toHaveValue(
    "coupon.code",
  );
  await expect(settings.getByLabel("Success next step")).toHaveValue("end");
  await expect(settings.getByLabel("Failure next step")).toHaveValue("end");
  await expect(settings.getByLabel("Header value 1")).toHaveAttribute(
    "type",
    "password",
  );
  await expect(settings.getByLabel("Address", { exact: true })).toHaveAttribute(
    "readonly",
    "",
  );
  await expect(settings.getByLabel("Address", { exact: true })).not.toHaveValue(
    /fictional-query/,
  );
  await settings.getByLabel("Custom JSON body").fill('{"unsaved":true}');
  await settings
    .getByRole("button", {
      name: "Reveal saved address and header values",
      exact: true,
    })
    .click();
  await expect(settings.getByLabel("Header value 1")).toHaveValue(
    "fictional-value",
  );
  await expect(settings.getByLabel("Address", { exact: true })).toHaveValue(
    "https://example.com/controlled?api_key=fictional-query",
  );
  await expect(settings.getByLabel("Custom JSON body")).toHaveValue(
    '{"unsaved":true}',
  );
  await page.getByRole("button", { name: "Save draft", exact: true }).click();
  await expect(page.getByRole("status")).toContainText("Draft saved");
  await settings.evaluate((el) => {
    el.scrollTop = 0;
  });
  await page.screenshot({
    path: "../.cache/http-request-settings.png",
    animations: "disabled",
  });
  await page.setViewportSize({ width: 390, height: 844 });
  await settings.getByLabel("Method", { exact: true }).scrollIntoViewIfNeeded();
  expect(
    await page
      .locator("#workspace-main")
      .evaluate((el) => el.scrollWidth <= el.clientWidth),
  ).toBe(true);
  await page.screenshot({
    path: "../.cache/http-request-mobile.png",
    animations: "disabled",
  });
  await page.setViewportSize({ width: 1440, height: 1000 });
  await page.getByRole("button", { name: "Activate bot", exact: true }).click();
  await expect(page.getByRole("status")).toContainText("Bot active");
  await expect(settings.getByLabel("Address", { exact: true })).toBeDisabled();
  await page.setViewportSize({ width: 390, height: 844 });
  expect(
    await page
      .locator("#workspace-main")
      .evaluate((el) => el.scrollWidth <= el.clientWidth),
  ).toBe(true);
});
