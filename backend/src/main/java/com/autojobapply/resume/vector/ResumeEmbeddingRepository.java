package com.autojobapply.resume.vector;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@Repository
public class ResumeEmbeddingRepository {

    private final JdbcTemplate jdbcTemplate;

    public ResumeEmbeddingRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public void updateEmbedding(UUID chunkId, UUID userId, float[] embedding) {
        jdbcTemplate.update(
                "UPDATE resume_chunks SET embedding = ?::vector WHERE id = ? AND user_id = ?",
                toVectorLiteral(embedding),
                chunkId,
                userId
        );
    }

    public List<SimilarChunk> similaritySearch(
            UUID userId,
            float[] queryEmbedding,
            int topK,
            double minSimilarity,
            UUID resumeId,
            String sectionType
    ) {
        String vector = toVectorLiteral(queryEmbedding);
        StringBuilder sql = new StringBuilder("""
                SELECT c.id, c.resume_version_id, c.chunk_index, c.content,
                       (1 - (c.embedding <=> ?::vector)) AS similarity
                FROM resume_chunks c
                JOIN resume_versions v ON v.id = c.resume_version_id
                WHERE c.user_id = ?
                  AND c.embedding IS NOT NULL
                """);
        List<Object> args = new java.util.ArrayList<>();
        args.add(vector);
        args.add(userId);
        if (resumeId != null) {
            sql.append(" AND v.resume_id = ? ");
            args.add(resumeId);
        }
        if (sectionType != null && !sectionType.isBlank()) {
            sql.append(" AND COALESCE(c.metadata->>'sectionType', '') = ? ");
            args.add(sectionType);
        }
        sql.append("""
                  AND (1 - (c.embedding <=> ?::vector)) >= ?
                ORDER BY c.embedding <=> ?::vector
                LIMIT ?
                """);
        args.add(vector);
        args.add(minSimilarity);
        args.add(vector);
        args.add(topK);

        return jdbcTemplate.query(sql.toString(), (rs, rowNum) -> new SimilarChunk(
                (UUID) rs.getObject("id"),
                (UUID) rs.getObject("resume_version_id"),
                rs.getInt("chunk_index"),
                rs.getString("content"),
                rs.getDouble("similarity")
        ), args.toArray());
    }

    public static String toVectorLiteral(float[] embedding) {
        StringBuilder builder = new StringBuilder("[");
        for (int i = 0; i < embedding.length; i++) {
            if (i > 0) {
                builder.append(',');
            }
            builder.append(embedding[i]);
        }
        builder.append(']');
        return builder.toString();
    }

    public record SimilarChunk(
            UUID chunkId,
            UUID resumeVersionId,
            int chunkIndex,
            String content,
            double similarity
    ) {
    }
}
