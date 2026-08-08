package com.autojobapply.discovery.source;

import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Curated in-process permitted feed for development and CI.
 * Replace with official partner APIs only; never add scrapers or CAPTCHA bypasses.
 */
@Component
public class CuratedPermittedJobFeed implements PermittedJobSource {

    private static final List<DiscoveredJob> CATALOG = List.of(
            new DiscoveredJob(
                    "feed-java-1",
                    "Java Backend Engineer",
                    "Acme Systems",
                    "Remote",
                    "Build Spring Boot APIs with PostgreSQL and Redis.",
                    List.of("Java", "Spring Boot", "PostgreSQL"),
                    3,
                    "FULL_TIME",
                    "https://jobs.example.com/official/java-backend"
            ),
            new DiscoveredJob(
                    "feed-fullstack-2",
                    "Full Stack Engineer",
                    "Northwind Labs",
                    "Bengaluru",
                    "TypeScript, React, and Java services for internal tools.",
                    List.of("TypeScript", "React", "Java"),
                    2,
                    "FULL_TIME",
                    "https://jobs.example.com/official/fullstack"
            ),
            new DiscoveredJob(
                    "feed-data-3",
                    "Data Platform Engineer",
                    "Contoso Analytics",
                    "Hyderabad",
                    "Pipelines and warehouse integrations with strong SQL skills.",
                    List.of("SQL", "Python", "Kafka"),
                    4,
                    "FULL_TIME",
                    "https://jobs.example.com/official/data-platform"
            )
    );

    @Override
    public String sourceName() {
        return "PERMITTED_FEED";
    }

    @Override
    public List<DiscoveredJob> discover(String query, int limit) {
        String q = query == null ? "" : query.toLowerCase(Locale.ROOT);
        List<DiscoveredJob> matches = new ArrayList<>();
        for (DiscoveredJob job : CATALOG) {
            String hay = (job.title() + " " + job.company() + " " + job.description() + " " + String.join(" ", job.skills()))
                    .toLowerCase(Locale.ROOT);
            if (q.isBlank() || hay.contains(q)) {
                matches.add(job);
            }
            if (matches.size() >= Math.max(1, limit)) {
                break;
            }
        }
        return matches;
    }
}
