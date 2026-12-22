package com.claimit.domain;

import com.claimit.domain.Enums.RiskLevel;
import com.claimit.domain.Risk.Assessment;
import com.claimit.domain.Risk.Facts;
import com.claimit.domain.Risk.Rule;
import com.claimit.domain.Risk.Settings;

import java.util.List;

/** Deterministic: the same facts and settings always give the same result. It never changes a claim. */
public final class RiskEngine {
    private final Settings settings;
    private final List<Rule> rules = List.of(
            new RiskRules.ClaimFrequencyRule(),
            new RiskRules.PolicyTimingRule(),
            new RiskRules.DuplicateClaimRule(),
            new RiskRules.ClaimAmountRule(),
            new RiskRules.MissingDocumentRule());

    public RiskEngine(Settings settings) {
        this.settings = settings;
    }

    public Assessment assess(Facts facts) {
        var results = rules.stream().map(r -> r.evaluate(facts, settings)).toList();
        int score = Math.min(100, results.stream().mapToInt(Risk.RuleResult::points).sum());
        return new Assessment(score, levelFor(score), settings.version(), results);
    }

    public RiskLevel levelFor(int score) {
        if (score >= settings.highFrom()) return RiskLevel.HIGH;
        return score >= settings.mediumFrom() ? RiskLevel.MEDIUM : RiskLevel.LOW;
    }
}
