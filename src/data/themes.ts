import {
  AppDateFormat,
  AppThemePalette,
  BiologicalStatus,
  BirthOrder,
  ConnectionStyleConfig,
  EdgeColorToken,
  EdgeLineStyle,
  EventType,
  Gender,
  LendingDirection,
  MemoryEmotionColor,
  MemoryType,
  PartnershipStatus,
  RelationshipType,
} from '../types/models';

export interface PaletteMeta {
  id: AppThemePalette;
  name: string;
  description: string;
  swatches: [string, string, string];
  themeColorLight: string;
  themeColorDark: string;
}

export const THEME_PALETTES: PaletteMeta[] = [
  {
    id: AppThemePalette.HERITAGE_NAVY,
    name: 'Heritage Navy',
    description: 'Navy blue, alabaster, ochre gold & sage teal',
    swatches: ['#0F2547', '#0D9488', '#D97706'],
    themeColorLight: '#0F2547',
    themeColorDark: '#091322',
  },
  {
    id: AppThemePalette.BOTANICAL_SAGE,
    name: 'Botanical Sage',
    description: 'Forest emerald, moss & warm amber',
    swatches: ['#1B4332', '#2D6A4F', '#B45309'],
    themeColorLight: '#1B4332',
    themeColorDark: '#0A1711',
  },
  {
    id: AppThemePalette.ROYAL_ORCHID,
    name: 'Royal Orchid',
    description: 'Deep plum, rose & champagne gold',
    swatches: ['#5B21B6', '#DB2777', '#D97706'],
    themeColorLight: '#5B21B6',
    themeColorDark: '#110B22',
  },
  {
    id: AppThemePalette.SUNSET_TERRACOTTA,
    name: 'Terracotta Sun',
    description: 'Warm clay, coral rose & deep teal',
    swatches: ['#B45309', '#BE123C', '#0F766E'],
    themeColorLight: '#B45309',
    themeColorDark: '#1A1008',
  },
  {
    id: AppThemePalette.OCEAN_HORIZON,
    name: 'Ocean Horizon',
    description: 'Cerulean blue, seafoam & rose',
    swatches: ['#0369A1', '#0D9488', '#E11D48'],
    themeColorLight: '#0369A1',
    themeColorDark: '#071622',
  },
  {
    id: AppThemePalette.CLASSIC_ESPRESSO,
    name: 'Classic Gold',
    description: 'Charcoal espresso, antique gold & teal',
    swatches: ['#44403C', '#B45309', '#0F766E'],
    themeColorLight: '#44403C',
    themeColorDark: '#141210',
  },
];

export const EDGE_COLORS: Record<EdgeColorToken, {label: string; hex: string}> = {
  [EdgeColorToken.NAVY]: {label: 'Heritage Navy', hex: '#1E3A8A'},
  [EdgeColorToken.TEAL]: {label: 'Sage Teal', hex: '#0D9488'},
  [EdgeColorToken.CORAL]: {label: 'Rose Coral', hex: '#E11D48'},
  [EdgeColorToken.GOLD]: {label: 'Warm Gold', hex: '#D97706'},
  [EdgeColorToken.PURPLE]: {label: 'Royal Plum', hex: '#7C3AED'},
  [EdgeColorToken.SLATE]: {label: 'Soft Slate', hex: '#64748B'},
  [EdgeColorToken.EMERALD]: {label: 'Forest Emerald', hex: '#059669'},
  [EdgeColorToken.ROSE]: {label: 'Berry Rose', hex: '#BE185D'},
};

export const EDGE_LINE_STYLES: Record<EdgeLineStyle, {label: string; dashArray?: string}> = {
  [EdgeLineStyle.SOLID]: {label: 'Solid'},
  [EdgeLineStyle.DASHED]: {label: 'Dashed', dashArray: '8 5'},
  [EdgeLineStyle.DOTTED]: {label: 'Dotted', dashArray: '2 5'},
  [EdgeLineStyle.DOUBLE]: {label: 'Double'},
  [EdgeLineStyle.DASH_DOT]: {label: 'Dash-Dot', dashArray: '9 4 2 4'},
  [EdgeLineStyle.WAVE]: {label: 'Wave'},
  [EdgeLineStyle.ARROW]: {label: 'Arrow'},
  [EdgeLineStyle.GLOW]: {label: 'Bold Glow'},
};

export const DEFAULT_CONNECTION_STYLES: ConnectionStyleConfig = {
  parentChild: {lineStyle: EdgeLineStyle.SOLID, colorToken: EdgeColorToken.NAVY},
  partnership: {lineStyle: EdgeLineStyle.SOLID, colorToken: EdgeColorToken.CORAL},
  guardianship: {lineStyle: EdgeLineStyle.SOLID, colorToken: EdgeColorToken.TEAL},
  siblingFallback: {lineStyle: EdgeLineStyle.SOLID, colorToken: EdgeColorToken.GOLD},
  customDefault: {lineStyle: EdgeLineStyle.DASHED, colorToken: EdgeColorToken.PURPLE},
  nonBioOverrideStyle: EdgeLineStyle.DASHED,
};

export const RELATIONSHIP_TYPE_LABELS: Record<RelationshipType, string> = {
  [RelationshipType.PARENT_CHILD]: 'Parent → Child',
  [RelationshipType.PARTNERSHIP]: 'Spouse / Partner',
  [RelationshipType.GUARDIANSHIP]: 'Guardian → Ward',
  [RelationshipType.SIBLING_FALLBACK]: 'Sibling',
  [RelationshipType.CUSTOM]: 'Custom Relationship',
};

export const BIOLOGICAL_STATUS_LABELS: Record<BiologicalStatus, string> = {
  [BiologicalStatus.BIOLOGICAL]: 'Biological',
  [BiologicalStatus.ADOPTIVE]: 'Adoptive',
  [BiologicalStatus.STEP]: 'Step',
  [BiologicalStatus.FOSTER]: 'Foster',
  [BiologicalStatus.LEGAL]: 'Legal',
  [BiologicalStatus.CEREMONIAL]: 'Ceremonial',
  [BiologicalStatus.SOCIAL]: 'Social / Chosen',
  [BiologicalStatus.UNKNOWN]: 'Unknown',
};

export const PARTNERSHIP_STATUS_LABELS: Record<PartnershipStatus, string> = {
  [PartnershipStatus.NONE]: 'N/A',
  [PartnershipStatus.MARRIED]: 'Married',
  [PartnershipStatus.DIVORCED]: 'Divorced',
  [PartnershipStatus.SEPARATED]: 'Separated',
  [PartnershipStatus.WIDOWED]: 'Widowed',
};

export const GENDER_LABELS: Record<Gender, string> = {
  [Gender.FEMALE]: 'Female',
  [Gender.MALE]: 'Male',
  [Gender.NON_BINARY]: 'Non-binary',
  [Gender.OTHER]: 'Other',
  [Gender.UNKNOWN]: 'Unspecified',
};

export const BIRTH_ORDER_LABELS: Record<BirthOrder, string> = {
  [BirthOrder.ELDER]: 'Elder',
  [BirthOrder.MIDDLE]: 'Middle',
  [BirthOrder.YOUNGER]: 'Younger',
  [BirthOrder.ONLY]: 'Only Child',
  [BirthOrder.UNKNOWN]: 'Unspecified',
};

export const EVENT_TYPE_LABELS: Record<EventType, string> = {
  [EventType.BIRTHDAY]: 'Birthday',
  [EventType.WEDDING_ANNIVERSARY]: 'Wedding Anniversary',
  [EventType.DEATH_ANNIVERSARY]: 'Remembrance Day',
  [EventType.FAMILY_FUNCTION]: 'Family Function',
  [EventType.CUSTOM]: 'Custom Event',
};

export const MEMORY_TYPE_LABELS: Record<MemoryType, string> = {
  [MemoryType.PHOTO]: 'Photo',
  [MemoryType.STORY]: 'Story',
  [MemoryType.TRADITION]: 'Family Tradition',
  [MemoryType.EVENT]: 'Family Event',
  [MemoryType.VOICE_NOTE]: 'Voice Note',
};

export const MEMORY_EMOTION_META: Record<
  MemoryEmotionColor,
  {label: string; shortLabel: string; hex: string; softBg: string}
> = {
  [MemoryEmotionColor.NONE]: {
    label: 'Warm Heritage (Default)',
    shortLabel: 'Default',
    hex: '#B45309',
    softBg: 'rgba(217, 119, 6, 0.12)',
  },
  [MemoryEmotionColor.GREEN]: {
    label: 'Green Emotion (Joy / Gratitude)',
    shortLabel: 'Green',
    hex: '#15803D',
    softBg: 'rgba(21, 128, 61, 0.12)',
  },
  [MemoryEmotionColor.BLUE]: {
    label: 'Blue Emotion (Reflection / Wisdom)',
    shortLabel: 'Blue',
    hex: '#1D4ED8',
    softBg: 'rgba(29, 78, 216, 0.12)',
  },
  [MemoryEmotionColor.RED]: {
    label: 'Red Emotion (Love / Milestone)',
    shortLabel: 'Red',
    hex: '#DC2626',
    softBg: 'rgba(220, 38, 38, 0.12)',
  },
};

export const LENDING_DIRECTION_LABELS: Record<
  LendingDirection,
  {label: string; short: string; dateLabel: string; prep: string}
> = {
  [LendingDirection.LENT]: {
    label: 'Lent (Given)',
    short: 'Lent',
    dateLabel: 'Date Given',
    prep: 'Given to',
  },
  [LendingDirection.BORROWED]: {
    label: 'Borrowed (Taken)',
    short: 'Borrowed',
    dateLabel: 'Date Taken',
    prep: 'Taken from',
  },
};

export const DATE_FORMAT_META: Record<
  AppDateFormat,
  {label: string; example: string; description: string}
> = {
  [AppDateFormat.DD_MM_YYYY]: {
    label: 'DD/MM/YYYY',
    example: '12/04/1985',
    description: 'Day first',
  },
  [AppDateFormat.MM_DD_YYYY]: {
    label: 'MM/DD/YYYY',
    example: '04/12/1985',
    description: 'Month first',
  },
  [AppDateFormat.YYYY_MM_DD]: {
    label: 'YYYY-MM-DD',
    example: '1985-04-12',
    description: 'ISO year first',
  },
};

export function getConnectionSpec(config: ConnectionStyleConfig, type: RelationshipType) {
  switch (type) {
    case RelationshipType.PARENT_CHILD:
      return config.parentChild;
    case RelationshipType.PARTNERSHIP:
      return config.partnership;
    case RelationshipType.GUARDIANSHIP:
      return config.guardianship;
    case RelationshipType.SIBLING_FALLBACK:
      return config.siblingFallback;
    case RelationshipType.CUSTOM:
      return config.customDefault;
  }
}
