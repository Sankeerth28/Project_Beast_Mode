import React from 'react';
import type { MuscleVolumeStatus } from '../core/ascensionEngine';

interface MuscleMapSvgProps {
  data: MuscleVolumeStatus[];
  side: 'FRONT' | 'BACK';
  selectedMuscle: string | null;
  onSelect: (muscle: string) => void;
}

function colorForSets(sets: number): string {
  if (sets >= 16) return '#F43F5E';
  if (sets >= 8) return '#D4AF37';
  if (sets >= 3) return '#38BDF8';
  return '#262B38';
}

export const MuscleMapSvg: React.FC<MuscleMapSvgProps> = ({ data, side, selectedMuscle, onSelect }) => {
  const byName = new Map(data.map((m) => [m.muscle, m]));
  const fill = (name: string) => colorForSets(byName.get(name as MuscleVolumeStatus['muscle'])?.effectiveSets ?? 0);
  const stroke = (name: string) => (selectedMuscle === name ? '#F5D87A' : '#0E1016');

  const partProps = (name: string) => ({
    fill: fill(name),
    stroke: stroke(name),
    strokeWidth: selectedMuscle === name ? 2.5 : 1.2,
    className: 'cursor-pointer transition-opacity hover:opacity-85',
    onClick: () => onSelect(name),
  });

  if (side === 'FRONT') {
    return (
      <svg viewBox="0 0 220 420" className="w-full max-w-[230px] mx-auto select-none" role="img" aria-label="Front anatomical muscle map">
        {/* Head */}
        <circle cx="110" cy="34" r="20" fill="#1C202B" stroke="#2F3545" strokeWidth="1.5" />
        {/* Neck */}
        <rect x="100" y="54" width="20" height="16" rx="4" fill="#1C202B" />
        {/* Delts */}
        <ellipse cx="64" cy="88" rx="16" ry="18" {...partProps('Front Delts')} />
        <ellipse cx="156" cy="88" rx="16" ry="18" {...partProps('Front Delts')} />
        <ellipse cx="52" cy="96" rx="9" ry="15" {...partProps('Side Delts')} />
        <ellipse cx="168" cy="96" rx="9" ry="15" {...partProps('Side Delts')} />
        {/* Upper & Mid Chest */}
        <path d="M74 78 Q110 70 146 78 L142 96 Q110 92 78 96 Z" {...partProps('Upper Chest')} />
        <path d="M78 96 Q110 92 142 96 L138 122 Q110 128 82 122 Z" {...partProps('Mid/Lower Chest')} />
        {/* Abs */}
        <rect x="88" y="126" width="44" height="66" rx="10" {...partProps('Abs')} />
        {/* Biceps */}
        <rect x="44" y="114" width="18" height="44" rx="8" {...partProps('Biceps')} />
        <rect x="158" y="114" width="18" height="44" rx="8" {...partProps('Biceps')} />
        {/* Forearms */}
        <rect x="38" y="160" width="16" height="52" rx="7" {...partProps('Forearms')} />
        <rect x="166" y="160" width="16" height="52" rx="7" {...partProps('Forearms')} />
        {/* Pelvis */}
        <path d="M84 196 L136 196 L142 222 L78 222 Z" fill="#1C202B" stroke="#2F3545" />
        {/* Quads */}
        <path d="M76 226 L106 226 L104 316 L80 316 Z" {...partProps('Quads')} />
        <path d="M114 226 L144 226 L140 316 L116 316 Z" {...partProps('Quads')} />
        {/* Calves */}
        <rect x="82" y="324" width="20" height="68" rx="9" {...partProps('Calves')} />
        <rect x="118" y="324" width="20" height="68" rx="9" {...partProps('Calves')} />
      </svg>
    );
  }

  return (
    <svg viewBox="0 0 220 420" className="w-full max-w-[230px] mx-auto select-none" role="img" aria-label="Back anatomical muscle map">
      <circle cx="110" cy="34" r="20" fill="#1C202B" stroke="#2F3545" strokeWidth="1.5" />
      <rect x="100" y="54" width="20" height="16" rx="4" fill="#1C202B" />
      {/* Upper Back / Traps */}
      <path d="M78 72 L142 72 L134 114 L86 114 Z" {...partProps('Upper Back')} />
      {/* Rear Delts */}
      <ellipse cx="62" cy="88" rx="14" ry="15" {...partProps('Rear Delts')} />
      <ellipse cx="158" cy="88" rx="14" ry="15" {...partProps('Rear Delts')} />
      {/* Lats */}
      <path d="M74 114 L108 114 L106 168 L80 156 Z" {...partProps('Lats')} />
      <path d="M112 114 L146 114 L140 156 L114 168 Z" {...partProps('Lats')} />
      {/* Triceps */}
      <rect x="44" y="110" width="18" height="46" rx="8" {...partProps('Triceps')} />
      <rect x="158" y="110" width="18" height="46" rx="8" {...partProps('Triceps')} />
      {/* Forearms */}
      <rect x="38" y="160" width="16" height="52" rx="7" {...partProps('Forearms')} />
      <rect x="166" y="160" width="16" height="52" rx="7" {...partProps('Forearms')} />
      {/* Lower Back */}
      <rect x="88" y="160" width="44" height="34" rx="8" {...partProps('Lower Back')} />
      {/* Glutes */}
      <ellipse cx="94" cy="216" rx="20" ry="20" {...partProps('Glutes')} />
      <ellipse cx="126" cy="216" rx="20" ry="20" {...partProps('Glutes')} />
      {/* Hamstrings */}
      <rect x="78" y="238" width="26" height="78" rx="10" {...partProps('Hamstrings')} />
      <rect x="116" y="238" width="26" height="78" rx="10" {...partProps('Hamstrings')} />
      {/* Calves */}
      <rect x="82" y="324" width="20" height="68" rx="9" {...partProps('Calves')} />
      <rect x="118" y="324" width="20" height="68" rx="9" {...partProps('Calves')} />
    </svg>
  );
};
