package com.autojobapply.matching;

import com.autojobapply.matching.scoring.DeterministicMatchScorer;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class DeterministicMatchScorerTest {

    @Test
    void exactSkillMatchProducesStrongSignal() {
        var result = DeterministicMatchScorer.score(
                List.of("java", "spring boot"),
                List.of("java", "spring boot", "postgresql"),
                "5 years experience with Java and Spring Boot",
                3,
                0.9
        );
        assertThat(result.matchedSkills()).contains("java", "spring boot");
        assertThat(result.missingSkills()).isEmpty();
        assertThat(result.overallScore().doubleValue()).isGreaterThan(0.8);
        assertThat(result.recommendation()).isIn("STRONG_MATCH", "GOOD_MATCH");
    }

    @Test
    void missingSkillsAndExperienceMismatchReduceScore() {
        var result = DeterministicMatchScorer.score(
                List.of("java", "kubernetes", "aws"),
                List.of("java"),
                "1 year experience",
                5,
                0.2
        );
        assertThat(result.matchedSkills()).containsExactly("java");
        assertThat(result.missingSkills()).contains("kubernetes", "aws");
        assertThat(result.experienceMatch().doubleValue()).isLessThan(0.7);
        assertThat(result.recommendation()).isIn("PARTIAL_MATCH", "POOR_MATCH");
    }

    @Test
    void recommendationThresholdsAreDeterministic() {
        assertThat(DeterministicMatchScorer.recommendationFor(0.9)).isEqualTo("STRONG_MATCH");
        assertThat(DeterministicMatchScorer.recommendationFor(0.75)).isEqualTo("GOOD_MATCH");
        assertThat(DeterministicMatchScorer.recommendationFor(0.5)).isEqualTo("PARTIAL_MATCH");
        assertThat(DeterministicMatchScorer.recommendationFor(0.2)).isEqualTo("POOR_MATCH");
    }
}
