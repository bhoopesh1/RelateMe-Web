import React, {useState} from 'react';
import {Person} from '../types/models';

const AVATAR_TONES = [
  {bg: '#0F2547', text: '#F8FAFC'},
  {bg: '#0D9488', text: '#FFFFFF'},
  {bg: '#B45309', text: '#FFFFFF'},
  {bg: '#5B21B6', text: '#FFFFFF'},
  {bg: '#1B4332', text: '#F8FAFC'},
  {bg: '#0369A1', text: '#FFFFFF'},
];

function getInitials(name: string): string {
  const parts = (name || '?').trim().split(/\s+/).filter(Boolean);
  if (parts.length === 1) return parts[0].slice(0, 2).toUpperCase();
  return `${parts[0][0]}${parts[parts.length - 1][0]}`.toUpperCase();
}

function hashTone(seed: string) {
  let h = 0;
  for (let i = 0; i < seed.length; i++) {
    h = (h * 31 + seed.charCodeAt(i)) % 997;
  }
  return AVATAR_TONES[h % AVATAR_TONES.length];
}

interface PersonAvatarProps {
  person: Pick<Person, 'id' | 'fullName' | 'photoUri' | 'living'>;
  size?: 'sm' | 'md' | 'lg' | 'xl';
  privacyBlur?: boolean;
}

export const PersonAvatar: React.FC<PersonAvatarProps> = ({person, size = 'md', privacyBlur = false}) => {
  const [imgError, setImgError] = useState(false);
  const sizeClass =
    size === 'sm'
      ? 'h-8 w-8 text-[11px]'
      : size === 'md'
        ? 'h-10 w-10 text-xs'
        : size === 'lg'
          ? 'h-12 w-12 text-sm'
          : 'h-16 w-16 text-lg';

  const tone = person.living ? hashTone(person.id || person.fullName) : {bg: '#64748B', text: '#F8FAFC'};

  if (person.photoUri && !imgError) {
    return (
      <img
        src={person.photoUri}
        alt={person.fullName}
        referrerPolicy="no-referrer"
        onError={() => setImgError(true)}
        className={`${sizeClass} shrink-0 rounded-full object-cover border border-[var(--rm-border)] ${
          !person.living ? 'grayscale' : ''
        } ${privacyBlur ? 'blur-[2px]' : ''}`}
      />
    );
  }

  return (
    <div
      className={`${sizeClass} flex shrink-0 items-center justify-center rounded-full font-semibold tracking-wide select-none ${
        !person.living ? 'ring-1 ring-[var(--rm-deceased)] ring-offset-1 ring-offset-[var(--rm-surface)]' : ''
      } ${privacyBlur ? 'blur-[2px]' : ''}`}
      style={{backgroundColor: tone.bg, color: tone.text}}
      aria-hidden="true"
    >
      {getInitials(person.fullName)}
    </div>
  );
};
