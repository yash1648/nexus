package com.nexus.ai.rag;

import com.nexus.ai.rag.reranking.NexusReranker;
import com.nexus.ai.rag.context.NexusContextBuilder;
import com.nexus.ai.rag.citation.NexusCitationValidator;
import com.nexus.ai.rag.citation.NexusCitationValidator.ValidCitation;
import com.nexus.ai.rag.query.NexusQueryAnalyzer;
import com.nexus.ai.rag.query.NexusQueryRewriter;
import com.nexus.ai.rag.retrieval.NexusRetriever;
import com.nexus.ai.rag.retrieval.RetrievedChunk;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.UUID;

/**
 * Orchestrates the RAG pipeline:
 * Query → Analyze → Rewrite → Retrieve → Rerank → Build Context → Generate → Validate Citations
 */
@Service
public class NexusRagService {

    private static final Logger log = LoggerFactory.getLogger(NexusRagService.class);

    private final NexusQueryAnalyzer queryAnalyzer;
    private final NexusQueryRewriter queryRewriter;
    private final NexusRetriever retriever;
    private final NexusReranker reranker;
    private final NexusContextBuilder contextBuilder;
    private final NexusCitationValidator citationValidator;
    private final ChatClient chatClient;

    public NexusRagService(NexusQueryAnalyzer queryAnalyzer,
                           NexusQueryRewriter queryRewriter,
                           NexusRetriever retriever,
                           NexusReranker reranker,
                           NexusContextBuilder contextBuilder,
                           NexusCitationValidator citationValidator,
                           ChatClient chatClient) {
        this.queryAnalyzer = queryAnalyzer;
        this.queryRewriter = queryRewriter;
        this.retriever = retriever;
        this.reranker = reranker;
        this.contextBuilder = contextBuilder;
        this.citationValidator = citationValidator;
        this.chatClient = chatClient;
    }

    /**
     * Process a question through the full RAG pipeline.
     */
    public RagResult answer(UUID knowledgeSpaceId, String question, List<UUID> documentIds, List<ConversationMessage> history) {
        // 1. Analyze query
        var analysis = queryAnalyzer.analyze(question);
        log.debug("Query analysis: {}", analysis);

        // 2. Rewrite query with conversation context
        String rewrittenQuery = queryRewriter.rewrite(question, history);
        log.debug("Rewritten query: {}", rewrittenQuery);

        // 3. Retrieve candidates
        List<RetrievedChunk> candidates = retriever.retrieve(knowledgeSpaceId, rewrittenQuery, documentIds);
        log.info("RAG candidates={} reranked-pool query='{}'", candidates.size(), rewrittenQuery);

        // 4. Rerank
        List<RetrievedChunk> reranked = reranker.rerank(rewrittenQuery, candidates);
        log.info("RAG reranked={}", reranked.size());

        // 5. Build context with citation markers
        var context = contextBuilder.build(rewrittenQuery, reranked);
        log.info("RAG citedChunks={} ({})", context.citedChunks().size(),
                context.citedChunks().stream().map(c -> c.citationNumber()).toList());

        // 6. Generate answer
        String systemPrompt = buildSystemPrompt(context);
        String userPrompt = buildUserPrompt(question, context);

        ChatResponse response = chatClient.prompt()
                .system(systemPrompt)
                .user(userPrompt)
                .call()
                .chatResponse();

        String answer = NexusCitationValidator.normalize(response.getResult().getOutput().getText());

        // 7. Validate citations
        var validated = citationValidator.validate(answer, context.citedChunks());
        log.debug("Validated citations: {} valid, {} invalid", validated.validCitations().size(), validated.invalidCitations().size());

        return new RagResult(answer, validated.validCitations());
    }

    private String buildSystemPrompt(NexusContextBuilder.ContextResult context) {
        StringBuilder sb = new StringBuilder();
        sb.append("You are a helpful AI assistant that answers questions using ONLY the provided sources.\n\n");
        sb.append("GROUNDING RULES:\n");
        sb.append("1. Answer using ONLY the provided source documents.\n");
        sb.append("2. If the sources don't contain enough information, say so clearly.\n");
        sb.append("3. When making a claim from a source, cite it using [SOURCE X] where X is the source number.\n");
        sb.append("4. Do NOT invent source numbers, document names, page numbers, or quotations.\n");
        sb.append("5. Do NOT use your training knowledge to supplement the answer.\n\n");
        sb.append("SOURCES:\n");
        for (var source : context.citedChunks()) {
            sb.append(String.format("[SOURCE %d] Document: %s", source.citationNumber(), source.filename()));
            if (source.pageNumber() > 0) {
                sb.append(String.format(", Page: %d", source.pageNumber()));
            }
            if (source.sectionTitle() != null && !source.sectionTitle().isBlank()) {
                sb.append(String.format(", Section: %s", source.sectionTitle()));
            }
            sb.append("\n");
            sb.append(source.content()).append("\n\n");
        }
        return sb.toString();
    }

    private String buildUserPrompt(String question, NexusContextBuilder.ContextResult context) {
        return "Question: " + question;
    }

    /**
     * Simple conversation message for context.
     */
    public record ConversationMessage(String role, String content) {}

    /**
     * RAG answer plus the citations the model actually used (validated against context).
     */
    public record RagResult(String answer, List<ValidCitation> citations) {}
}