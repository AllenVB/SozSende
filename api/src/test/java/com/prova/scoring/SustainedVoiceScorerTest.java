package com.prova.scoring;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class SustainedVoiceScorerTest {

    final ScoringConfig config = TestScoringConfig.load();

    @Test
    void shouldGiveFullScoreWhenTargetReachedWithSteadyVoice() {
        ScoreCard card = SustainedVoiceScorer.score(12_000, 0.0, config);

        assertThat(card.total()).isEqualByComparingTo("100.0");
        assertThat(card.criteria()).singleElement().satisfies(c -> assertThat(c.criterion()).isEqualTo(Criterion.VOICE));
        assertThat(card.priorityFix()).isNull();
    }

    @Test
    void shouldAskForLongerSoundWhenShorterThanTarget() {
        ScoreCard card = SustainedVoiceScorer.score(6_000, 0.0, config);

        assertThat(card.total()).isEqualByComparingTo("70.0");
        assertThat(card.priorityFix().code()).isEqualTo("VOICE_SHORT");
        assertThat(card.priorityFix().params()).containsEntry("seconds", 6.0).containsEntry("target", 12.0);
    }

    @Test
    void shouldAskForSteadierVoiceWhenLoudnessWavers() {
        ScoreCard card = SustainedVoiceScorer.score(15_000, 0.3, config);

        assertThat(card.total()).isEqualByComparingTo("80.0");
        assertThat(card.priorityFix().code()).isEqualTo("VOICE_UNSTEADY");
    }

    @Test
    void shouldTreatUnknownSteadinessAsZero() {
        assertThat(SustainedVoiceScorer.stabilityScore(null, config.sustainedVoice())).isZero();
        assertThat(SustainedVoiceScorer.stabilityScore(5.0, config.sustainedVoice())).isZero();
    }
}
