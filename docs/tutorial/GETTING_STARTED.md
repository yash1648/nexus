# Getting Started with Nexus

This tutorial walks you through the core Nexus workflow: uploading documents to a knowledge space and asking questions grounded in those documents.

## Prerequisites

Nexus must be running. See the [Deployment Guide](../how-to/DEPLOYMENT.md) for setup instructions.

## Step 1: Register an Account

1. Open Nexus in your browser (default: http://localhost:5173).
2. Click the **Register** link on the login page.
3. Enter a **username** (at least 3 characters), your **email** address, and a **password** (at least 8 characters).
4. Click **Register**.
5. You are automatically logged in and redirected to the dashboard.

## Step 2: Create a Workspace

Workspaces are top-level containers that group your knowledge spaces.

1. From the dashboard, click **Create Workspace** or navigate to the workspace list.
2. Enter a **name** (e.g., "Research") and an optional **description**.
3. Click **Save**.

## Step 3: Create a Knowledge Space

Knowledge spaces are isolated document collections where you upload files and ask questions.

1. Inside your workspace, click **Create Knowledge Space**.
2. Enter a **name** (e.g., "AI Papers") and an optional **description**.
3. Optionally, set a **system prompt** to customize the AI assistant behavior.
4. Click **Save**.

You now have an empty knowledge space ready for documents.

## Step 4: Upload Documents

Nexus supports PDF, DOCX, TXT, and Markdown files.

1. Open the knowledge space you created.
2. Click **Upload** or drag files onto the upload area.
3. Select files from your computer. Multiple files are accepted.
4. Watch the processing status for each file:

   ```
   UPLOADED -> VALIDATING -> STORED -> EXTRACTING -> NORMALIZING
   -> CHUNKING -> EMBEDDING -> INDEXING -> READY
   ```

   If a file fails, the status shows `FAILED` with a reason. You can retry.

5. A file is usable once it reaches **READY** status. Processing time depends on file size and document count.

**Supported formats:**

| Format | Extractor | Notes |
|---|---|---|
| PDF | Apache PDFBox | Text content extraction |
| DOCX | Apache POI | Word document extraction |
| TXT | Plain text | UTF-8 text files |
| Markdown (.md) | Markdown extractor | Plain Markdown |

## Step 5: Select Sources

Before asking questions, specify which documents the AI should use.

1. In the knowledge space, go to the **Sources** panel.
2. Check the boxes next to the documents you want to include.
3. Only checked documents will be searched for relevant content.

## Step 6: Start a Conversation

1. Click **New Conversation** or open an existing conversation.
2. Type a question related to your documents. For example:

   - "What are the main topics covered in these documents?"
   - "Summarize the key findings."
   - "Compare the approaches described in the first two documents."

3. The AI response streams into the chat in real time.

## Step 7: View Citations

When the AI makes a claim based on a document, it marks the claim with a citation like `[1]` or `[2]`.

1. Click a citation number in the response.
2. A citation card appears showing:
   - The source document name
   - The page number (if available)
   - The quoted text the claim is based on
   - The similarity score

   This lets you verify every claim against the original source.

## Step 8: Continue the Conversation

1. Type follow-up questions in the chat input.
2. The conversation history is preserved. The AI uses conversation context to understand follow-up questions.
3. Switch between conversations using the conversation list.

## Step 9: Try Knowledge Space Isolation

Create a second knowledge space with a different set of documents.

1. Go back to the workspace.
2. Create a new knowledge space (e.g., "Architecture Docs").
3. Upload a completely different set of documents.
4. Ask the same question in both spaces.

You will see different answers because each space only searches its own documents. This isolation ensures that knowledge from one project never leaks into another.

## Example Questions

**For a collection of research papers:**

- "What methodology did the authors use in the third paper?"
- "List all the datasets mentioned across these documents."
- "Are there any contradictions between the findings of paper 1 and paper 4?"

**For product documentation:**

- "What are the installation steps?"
- "List all configuration options and their defaults."
- "What troubleshooting steps are recommended for connection errors?"

**For legal or policy documents:**

- "What are the key compliance requirements?"
- "Summarize Section 3 on data retention."
- "Compare the privacy policies of version 1 and version 2."

## Next Steps

- Read the [Architecture Guide](../architecture/ARCHITECTURE.md) to understand how Nexus processes documents and answers questions.
- Check the [API Reference](../api/API.md) if you want to integrate with Nexus programmatically.
- Review the [Deployment Guide](../how-to/DEPLOYMENT.md) for production configuration.
