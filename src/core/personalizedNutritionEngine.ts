import type { CustomRecipe, FoodItem, MealTemplate, UserProfile } from '../types/entities';

export type CompatibilityStatus = 'SAFE' | 'CAUTION' | 'AVOID';

export function evaluateDietAndAllergy(
  itemDiet: string,
  itemAllergens: string[],
  profile: UserProfile
): { status: CompatibilityStatus; reasons: string[] } {
  const reasons: string[] = [];
  const diet = profile.dietType;
  if (diet === 'Vegan' && itemDiet !== 'Vegan') {
    reasons.push(`Not Vegan (${itemDiet})`);
  } else if (diet === 'Veg' && (itemDiet === 'Non-Veg' || itemDiet === 'Eggetarian')) {
    reasons.push(`Conflicts with Vegetarian diet (${itemDiet})`);
  } else if (diet === 'Eggetarian' && itemDiet === 'Non-Veg') {
    reasons.push(`Conflicts with Eggetarian diet (${itemDiet})`);
  }

  const userAllergies = profile.allergies.map((a) => a.toLowerCase());
  for (const al of itemAllergens) {
    const low = al.toLowerCase();
    if (userAllergies.some((ua) => ua && (low.includes(ua) || ua.includes(low)))) {
      reasons.push(`Contains allergen: ${al}`);
    }
  }
  if (reasons.length > 0) return { status: 'AVOID', reasons };
  return { status: 'SAFE', reasons: [] };
}

export function getSafeProteinGapClosers(foods: FoodItem[], profile: UserProfile, remainingProteinG: number) {
  if (remainingProteinG <= 0) return [];
  return foods
    .filter((f) => f.proteinPer100g >= 10)
    .filter((f) => evaluateDietAndAllergy(f.dietType, f.allergens, profile).status === 'SAFE')
    .map((f) => {
      const targetG = Math.min(remainingProteinG, 28);
      const grams = Math.round((targetG / f.proteinPer100g) * 100);
      const cost = Math.round((f.estCostPer100gInr * grams) / 100);
      const kcal = Math.round((f.kcalPer100g * grams) / 100);
      return { food: f, grams, proteinG: Math.round(targetG), kcal, estCostInr: cost };
    })
    .sort((a, b) => a.estCostInr - b.estCostInr)
    .slice(0, 4);
}

export function getCompatibleTemplates(templates: MealTemplate[], profile: UserProfile) {
  return templates.map((t) => {
    const allergensGuess: string[] = [];
    const blob = (t.name + ' ' + t.items.map((i) => i.foodName).join(' ')).toLowerCase();
    if (blob.includes('egg')) allergensGuess.push('Egg');
    if (blob.includes('milk') || blob.includes('curd') || blob.includes('paneer') || blob.includes('whey')) allergensGuess.push('Dairy');
    if (blob.includes('soya') || blob.includes('soy')) allergensGuess.push('Soy');
    if (blob.includes('peanut')) allergensGuess.push('Peanuts');
    const compat = evaluateDietAndAllergy(t.dietType, allergensGuess, profile);
    return { template: t, compat };
  });
}

export function getCompatibleRecipes(recipes: CustomRecipe[], profile: UserProfile) {
  return recipes.filter((r) => evaluateDietAndAllergy(r.dietType, [], profile).status === 'SAFE');
}
