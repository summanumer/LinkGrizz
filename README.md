<div align="center">
  <img src="assets/linkgrizz-logo.png" alt="LinkGrizz" width="420" />
  <h1>LinkGrizz</h1>
  <p><strong>Unified messaging. Intelligent automation.</strong></p>
  <p>AI-powered customer engagement across messaging channels.</p>
  <p>
    <a href="#overview">Overview</a> ·
    <a href="#features">Features</a> ·
    <a href="#technology-stack">Technology</a> ·
    <a href="#security-and-data-protection">Security</a>
  </p>
</div>

---

## Overview

**LinkGrizz** is an AI-powered omnichannel SaaS platform developed by **Xponent99**. It is designed to bring customer conversations, intelligent chatbots, workflow automation and business integrations together in one workspace.

The platform enables businesses to connect with customers through WhatsApp, Facebook Messenger, Instagram and other supported channels, automate repetitive tasks, and deliver consistent customer experiences at scale.

## Features

### Conversation and workflow automation

- **Visual automation builder:** Design workflows using a drag-and-drop canvas.
- **Messages and media:** Send text, images, videos and documents.
- **Interactive conversations:** Ask questions, capture answers and route conversations using reply buttons.
- **Custom fields and variables:** Store subscriber information and reuse values across workflows.

### API integrations and extensibility

- **HTTP requests:** Connect to external APIs with configurable methods, headers and JSON payloads.
- **Response mappings:** Map API response values to workflow variables or subscriber custom fields.
- **Signed requests:** Authenticate outgoing HTTP calls using workspace signing keys.
- **Testing and call history:** Preview requests with simulated contacts or subscribers and inspect recent execution history.

### Messaging channels and workspace management

- **WhatsApp integration:** Configure Meta WhatsApp channels and receive webhook events.
- **Workspace access:** Session-based authentication and role-based permissions.

### Product direction

LinkGrizz is being developed as an extensible customer engagement platform, with AI-assisted query resolution, Facebook Messenger and Instagram messaging, broadcasts, and ecommerce workflows as part of its broader product scope. Channel availability depends on implementation and applicable platform approvals.

## Technology Stack

| Component | Technology |
| :--- | :--- |
| Frontend | Next.js, React, TypeScript |
| Backend | Java |
| Database | PostgreSQL |
| API integrations | HTTP / JSON, webhooks, Meta APIs |
| Authentication | Session-based authentication |
| Authorization | Role-based access control (RBAC) |

## Security and Data Protection

- Session-based authentication and workspace role-based permissions.
- Workspace signing keys for authenticated outgoing requests.
- Keep credentials, access tokens, signing keys and database connection strings outside source control.
- Use environment-specific configuration and HTTPS for production integrations.
- Protect customer conversations and subscriber data through access controls and appropriate data-handling practices.

## Development and Deployment

The application consists of a Next.js frontend, a Java backend and a PostgreSQL database. Configure the required environment variables and database connection before running the application locally. Refer to the repository's existing build configuration and environment templates for exact commands and settings.

Railway is the planned initial deployment platform. Production configuration should include HTTPS, secure secrets management, private database connectivity and scheduled database backups.

## Ownership

LinkGrizz is a product of **Xponent99**.

This repository contains proprietary software intended for authorized development and collaboration. No public or open-source license is granted.

---

<div align="center">
  <strong>LinkGrizz</strong> · A product of Xponent99
</div>
