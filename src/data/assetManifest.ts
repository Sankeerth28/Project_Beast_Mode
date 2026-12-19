import type {
  AchievementDefinition,
  CharacterAppearanceStyle,
  Exercise3DManifestEntry,
} from '../types/entities';

export const MISSION_ARENA_BG = '/images/img_mission_arena_bg_1796541586231.jpg';

export const CHARACTER_ARTWORK: Record<CharacterAppearanceStyle, string[]> = {
  GOD_ASCENSION: [
    '/images/img_warrior_initiate_1796556954491.jpg',
    '/images/img_warrior_recruit_1796558786006.jpg',
    '/images/img_warrior_warrior_1796558811456.jpg',
    '/images/img_warrior_spartan_1796558786690.jpg',
    '/images/img_warrior_titan_1796558813885.jpg',
    '/images/img_warrior_olympian_1796558816630.jpg',
    '/images/img_warrior_ascendant_1796558817590.jpg',
    '/images/img_warrior_demigod_1796558850014.jpg',
    '/images/img_warrior_greekgod_1796558850512.jpg',
    '/images/img_warrior_legacy_1796558849334.jpg',
  ],
  GODDESS_ASCENSION: [
    '/images/img_goddess_rank_0_initiate.jpg',
    '/images/img_goddess_rank_1_recruit.jpg',
    '/images/img_goddess_rank_2_warrior.jpg',
    '/images/img_goddess_rank_3_valkyrie.jpg',
    '/images/img_goddess_rank_4_titaness.jpg',
    '/images/img_goddess_rank_5_olympian.jpg',
    '/images/img_goddess_rank_6_ascendant.jpg',
    '/images/img_goddess_rank_7_demigoddess.jpg',
    '/images/img_goddess_rank_8_greek_goddess.jpg',
    '/images/img_goddess_rank_9_legacy.jpg',
  ],
  NEUTRAL_WARRIOR: [
    '/images/img_neutral_rank_0_initiate.jpg',
    '/images/img_neutral_rank_1_recruit.jpg',
    '/images/img_neutral_rank_2_warrior.jpg',
    '/images/img_neutral_rank_3_vanguard.jpg',
    '/images/img_neutral_rank_4_titan.jpg',
    '/images/img_neutral_rank_5_olympian.jpg',
    '/images/img_neutral_rank_6_ascendant.jpg',
    '/images/img_neutral_rank_7_paragon.jpg',
    '/images/img_neutral_rank_8_sovereign.jpg',
    '/images/img_neutral_rank_9_legacy.jpg',
  ],
};

export const CHARACTER_HERO_ARTWORK: Record<CharacterAppearanceStyle, string> = {
  GOD_ASCENSION: '/images/img_warrior_greekgod_1796558850512.jpg',
  GODDESS_ASCENSION: '/images/img_goddess_ascension_hero.jpg',
  NEUTRAL_WARRIOR: '/images/img_neutral_warrior_hero.jpg',
};

export function getCharacterArtwork(style: CharacterAppearanceStyle, rankIndex: number): string {
  const clamped = Math.max(0, Math.min(9, rankIndex));
  return CHARACTER_ARTWORK[style]?.[clamped] ?? CHARACTER_ARTWORK.GOD_ASCENSION[clamped];
}

export const TROPHY_ARTWORK: Record<AchievementDefinition['rarity'], string> = {
  Common: '/images/img_trophy_common_1796563118627.jpg',
  Uncommon: '/images/img_trophy_uncommon_1796563117941.jpg',
  Rare: '/images/img_trophy_rare_1796563118624.jpg',
  Epic: '/images/img_trophy_epic_1796563119208.jpg',
  Legendary: '/images/img_trophy_legendary_1796563094920.jpg',
};

let cachedManifest: Record<string, Exercise3DManifestEntry> | null = null;
let manifestPromise: Promise<Record<string, Exercise3DManifestEntry>> | null = null;

export async function loadExercise3DManifest(): Promise<Record<string, Exercise3DManifestEntry>> {
  if (cachedManifest) return cachedManifest;
  if (manifestPromise) return manifestPromise;
  manifestPromise = fetch('/models/exercise_3d_manifest.json')
    .then((r) => {
      if (!r.ok) throw new Error(`HTTP ${r.status}`);
      return r.json();
    })
    .then((data: { exercises?: Exercise3DManifestEntry[] }) => {
      const map: Record<string, Exercise3DManifestEntry> = {};
      for (const entry of data.exercises ?? []) {
        map[entry.exerciseId] = entry;
      }
      cachedManifest = map;
      return map;
    })
    .catch(() => {
      cachedManifest = {};
      return {};
    });
  return manifestPromise;
}

export function getExerciseThumbnailPath(entry?: Exercise3DManifestEntry | null): string | null {
  if (!entry?.thumbnailDrawableName) return null;
  return `/thumbs/${entry.thumbnailDrawableName}.png`;
}

export function getExerciseGlbPath(entry?: Exercise3DManifestEntry | null): string | null {
  if (!entry?.hasAnimated3DModel || !entry.assetPath) return null;
  return entry.assetPath.startsWith('/') ? entry.assetPath : `/${entry.assetPath}`;
}
