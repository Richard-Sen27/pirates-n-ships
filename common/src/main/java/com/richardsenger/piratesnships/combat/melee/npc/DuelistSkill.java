package com.richardsenger.piratesnships.combat.melee.npc;

/**
 * Skill presets from clumsy to dangerous. Reaction times are measured against the default wind-ups (4 to 8 ticks):
 * a clumsy sailor reacts after most attacks have already landed, a captain well inside the wind-up. The first six are
 * in order of strength; MOB4's pirate kinds appended theirs (config files store presets by name, so the order of the
 * old ones stays): the deckhand below the pirate (slower, parries less), the bosun between the pirate and the officer.
 */
public enum DuelistSkill {
    CLUMSY_SAILOR(new SkillTier(0.10, 12, 0.00)),
    SAILOR(new SkillTier(0.25, 9, 0.05)),
    NAVY_SOLDIER(new SkillTier(0.40, 7, 0.10)),
    PIRATE(new SkillTier(0.45, 6, 0.20)),
    NAVY_OFFICER(new SkillTier(0.60, 5, 0.25)),
    PIRATE_CAPTAIN(new SkillTier(0.80, 3, 0.40)),
    /** MOB4: a pirate deckhand, the lowest of the crew: below a navy soldier's parry, a pirate's reaction plus two. */
    PIRATE_DECKHAND(new SkillTier(0.35, 8, 0.12)),
    /** MOB4: a pirate bosun: parries between a pirate and an officer, reacts like an officer. */
    PIRATE_BOSUN(new SkillTier(0.52, 5, 0.22));

    private final SkillTier tier;

    DuelistSkill(SkillTier tier) {
        this.tier = tier;
    }

    /** The unscaled preset. */
    public SkillTier base() {
        return tier;
    }

    /** The preset with the config's NPC skill multiplier applied. */
    public SkillTier tier(double npcSkillMultiplier) {
        return tier.scaled(npcSkillMultiplier);
    }
}
