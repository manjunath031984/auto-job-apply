package com.autojobapply.discovery.source;

import java.util.List;

/**
 * Official/permitted job source only. Implementations must never scrape protected sites,
 * bypass CAPTCHA/anti-bot controls, or automate authenticated third-party portals.
 */
public interface PermittedJobSource {

    String sourceName();

    List<DiscoveredJob> discover(String query, int limit);

    record DiscoveredJob(
            String externalId,
            String title,
            String company,
            String location,
            String description,
            List<String> skills,
            Integer experienceYears,
            String employmentType,
            String sourceUrl
    ) {
    }
}
