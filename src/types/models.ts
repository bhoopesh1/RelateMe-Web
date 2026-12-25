export enum MainTab {
  HOME = 'home',
  TREES = 'trees',
  DISCOVER = 'discover',
  EVENTS = 'events',
  SETTINGS = 'profile',
}

export enum Gender {
  FEMALE = 'FEMALE',
  MALE = 'MALE',
  NON_BINARY = 'NON_BINARY',
  OTHER = 'OTHER',
  UNKNOWN = 'UNKNOWN',
}

export enum BirthOrder {
  ELDER = 'ELDER',
  MIDDLE = 'MIDDLE',
  YOUNGER = 'YOUNGER',
  ONLY = 'ONLY',
  UNKNOWN = 'UNKNOWN',
}

export enum RelationshipType {
  PARENT_CHILD = 'PARENT_CHILD',
  PARTNERSHIP = 'PARTNERSHIP',
  GUARDIANSHIP = 'GUARDIANSHIP',
  SIBLING_FALLBACK = 'SIBLING_FALLBACK',
  CUSTOM = 'CUSTOM',
}

export enum BiologicalStatus {
  BIOLOGICAL = 'BIOLOGICAL',
  ADOPTIVE = 'ADOPTIVE',
  STEP = 'STEP',
  FOSTER = 'FOSTER',
  LEGAL = 'LEGAL',
  CEREMONIAL = 'CEREMONIAL',
  SOCIAL = 'SOCIAL',
  UNKNOWN = 'UNKNOWN',
}

export enum PartnershipStatus {
  NONE = 'NONE',
  MARRIED = 'MARRIED',
  DIVORCED = 'DIVORCED',
  SEPARATED = 'SEPARATED',
  WIDOWED = 'WIDOWED',
}

export enum EventType {
  BIRTHDAY = 'BIRTHDAY',
  WEDDING_ANNIVERSARY = 'WEDDING_ANNIVERSARY',
  DEATH_ANNIVERSARY = 'DEATH_ANNIVERSARY',
  FAMILY_FUNCTION = 'FAMILY_FUNCTION',
  CUSTOM = 'CUSTOM',
}

export enum MemoryType {
  PHOTO = 'PHOTO',
  STORY = 'STORY',
  TRADITION = 'TRADITION',
  EVENT = 'EVENT',
  VOICE_NOTE = 'VOICE_NOTE',
}

export enum MemoryEmotionColor {
  NONE = 'NONE',
  GREEN = 'GREEN',
  BLUE = 'BLUE',
  RED = 'RED',
}

export enum MemoryFolderViewMode {
  SMART_LISTS = 'SMART_LISTS',
  TIMELINE = 'TIMELINE',
  MOSAIC = 'MOSAIC',
}

export enum MemoryGroupBy {
  EMOTION = 'EMOTION',
  TYPE = 'TYPE',
  PERIOD = 'PERIOD',
}

export enum LendingDirection {
  LENT = 'LENT',
  BORROWED = 'BORROWED',
}

export enum ThemeMode {
  LIGHT = 'LIGHT',
  DARK = 'DARK',
  SYSTEM = 'SYSTEM',
}

export enum AppThemePalette {
  HERITAGE_NAVY = 'HERITAGE_NAVY',
  BOTANICAL_SAGE = 'BOTANICAL_SAGE',
  ROYAL_ORCHID = 'ROYAL_ORCHID',
  SUNSET_TERRACOTTA = 'SUNSET_TERRACOTTA',
  OCEAN_HORIZON = 'OCEAN_HORIZON',
  CLASSIC_ESPRESSO = 'CLASSIC_ESPRESSO',
}

export enum AppDateFormat {
  DD_MM_YYYY = 'DD_MM_YYYY',
  MM_DD_YYYY = 'MM_DD_YYYY',
  YYYY_MM_DD = 'YYYY_MM_DD',
}

export enum TreeViewMode {
  SINGLE_BRANCH = 'SINGLE_BRANCH',
  FULL_NETWORK = 'FULL_NETWORK',
  ANCESTOR_TREE = 'ANCESTOR_TREE',
  DESCENDANT_TREE = 'DESCENDANT_TREE',
}

export enum VisualMode {
  TRADITIONAL_TREE = 'TRADITIONAL_TREE',
  NETWORK_GRAPH = 'NETWORK_GRAPH',
  STAR_ORBIT = 'STAR_ORBIT',
}

export enum EdgeColorToken {
  NAVY = 'NAVY',
  TEAL = 'TEAL',
  CORAL = 'CORAL',
  GOLD = 'GOLD',
  PURPLE = 'PURPLE',
  SLATE = 'SLATE',
  EMERALD = 'EMERALD',
  ROSE = 'ROSE',
}

export enum EdgeLineStyle {
  SOLID = 'SOLID',
  DASHED = 'DASHED',
  DOTTED = 'DOTTED',
  DOUBLE = 'DOUBLE',
  DASH_DOT = 'DASH_DOT',
  WAVE = 'WAVE',
  ARROW = 'ARROW',
  GLOW = 'GLOW',
}

export enum SpaceKind {
  FAMILY = 'FAMILY',
  ALTERNATE = 'ALTERNATE',
}

export interface ConnectionStyleSpec {
  lineStyle: EdgeLineStyle;
  colorToken: EdgeColorToken;
}

export interface ConnectionStyleConfig {
  parentChild: ConnectionStyleSpec;
  partnership: ConnectionStyleSpec;
  guardianship: ConnectionStyleSpec;
  siblingFallback: ConnectionStyleSpec;
  customDefault: ConnectionStyleSpec;
  nonBioOverrideStyle: EdgeLineStyle;
}

export interface FamilySpace {
  id: string;
  ownerId?: string;
  memberUids?: string[];
  spaceName: string;
  kind: SpaceKind;
  selfPersonId: string;
  createdAt: string;
  updatedAt: string;
}

export interface FamilyTree {
  id: string;
  spaceId: string;
  ownerId?: string;
  memberUids?: string[];
  treeName: string;
  description: string;
  branchCategory: string;
  referencePersonId: string;
  parentTreeId?: string;
  anchorPersonId?: string;
  rootPersonIds?: string[];
  personIds: string[];
  archived: boolean;
  approvalRequired?: boolean;
  version?: number;
  updatedBy?: string;
  updatedAt: string;
}

export interface Person {
  id: string;
  spaceId: string;
  ownerId?: string;
  memberUids?: string[];
  fullName: string;
  nickname: string;
  gender: Gender;
  birthDate: string; // YYYY-MM-DD
  deathDate: string; // YYYY-MM-DD or ''
  age?: number | null; // Optional manual age (displayed as ±1 range)
  birthOrder: BirthOrder;
  birthOrderRank?: number;
  living: boolean;
  photoUri: string;
  country: string;
  state: string;
  district?: string;
  city: string;
  place?: string;
  occupation: string;
  languagesSpoken: string[];
  notes: string;
  hiddenFromGuests?: boolean;
  isFavorite?: boolean;
  version?: number;
  updatedBy?: string;
  updatedAt: string;
}

export interface PersonPrivateContact {
  personId: string;
  spaceId: string;
  ownerId?: string;
  phone: string;
  email: string;
  privateNotes: string;
  updatedAt: string;
}

export interface Relationship {
  id: string;
  spaceId: string;
  ownerId?: string;
  memberUids?: string[];
  personAId: string; // parent / source / spouse A
  personBId: string; // child / target / spouse B
  type: RelationshipType;
  biologicalStatus: BiologicalStatus;
  partnershipStatus: PartnershipStatus;
  startDate: string;
  endDate: string;
  customForwardLabel: string;
  customInverseLabel: string;
  symmetric: boolean;
  customCategory: string;
  colorToken?: EdgeColorToken;
  lineStyle?: EdgeLineStyle;
  customTemplateId?: string;
  notes: string;
  version?: number;
  updatedBy?: string;
  updatedAt: string;
}

export interface CustomRelationTemplate {
  id: string;
  spaceId: string;
  ownerId?: string;
  memberUids?: string[];
  name: string;
  forwardLabel: string;
  inverseLabel: string;
  symmetric: boolean;
  category: string;
  colorToken: EdgeColorToken;
  lineStyle: EdgeLineStyle;
  updatedAt: string;
}

export interface CallingName {
  id: string;
  spaceId: string;
  ownerId?: string;
  memberUids?: string[];
  targetType: 'PERSON' | 'RELATION_KEY';
  targetId: string;
  languageCode: string;
  term: string;
  transliteration: string;
  pronunciation?: string;
  familyTradition?: string;
  preferred?: boolean;
  notes: string;
  updatedAt: string;
}

export interface FamilyEvent {
  id: string;
  spaceId: string;
  ownerId?: string;
  memberUids?: string[];
  personId?: string;
  title: string;
  type: EventType;
  date: string; // YYYY-MM-DD
  timezoneId?: string;
  reminderEnabled?: boolean;
  personIds: string[];
  notes: string;
  recurringYearly: boolean;
  updatedAt: string;
}

export interface FamilyMemory {
  id: string;
  spaceId: string;
  ownerId?: string;
  memberUids?: string[];
  title: string;
  type: MemoryType;
  emotionColor: MemoryEmotionColor;
  date: string; // YYYY-MM-DD
  personIds: string[];
  story: string;
  mediaUri: string;
  voiceNoteUri?: string;
  createdAtMillis?: number;
  updatedAt: string;
}

export interface LendingRecord {
  id: string;
  spaceId: string;
  ownerId?: string;
  memberUids?: string[];
  personId: string;
  personNameSnapshot?: string;
  direction: LendingDirection;
  itemKind: 'MONEY' | 'ITEM';
  title: string;
  amount: number;
  currency: string;
  date: string; // YYYY-MM-DD
  dueDate: string;
  settled: boolean;
  settledDate: string;
  notes: string;
  version?: number;
  updatedBy?: string;
  updatedAt: string;
}

export interface PreSyncBackupRecord {
  id: string;
  createdAt: string;
  label: string;
  snapshotJson: string;
}

export interface AppPreferences {
  themeMode: ThemeMode;
  palette: AppThemePalette;
  dateFormat: AppDateFormat;
  primaryLanguage: string;
  secondaryLanguage: string;
  comparisonLanguages: string[];
  regionalProfile?: string;
  defaultVisualMode?: VisualMode;
  rtlPreviewEnabled: boolean;
  screenPrivacyEnabled: boolean;
  defaultSpaceId: string;
  connectionStyles: ConnectionStyleConfig;
  pinHash: string; // format: salt:hash (PBKDF2-HMAC-SHA256)
  pinEnabled: boolean;
  pinFailedAttempts: number;
  pinLockedUntil: number;
  displayName: string;
}

export interface RelateMeSnapshot {
  schemaVersion: 1;
  app: 'Relate-Me';
  deviceId: string;
  deviceName: string;
  exportedAtMillis: number;
  spaces: FamilySpace[];
  trees: FamilyTree[];
  persons: Person[];
  privateContacts: PersonPrivateContact[];
  relationships: Relationship[];
  customTemplates: CustomRelationTemplate[];
  callingNames: CallingName[];
  events: FamilyEvent[];
  memories: FamilyMemory[];
  lendingRecords: LendingRecord[];
}

export interface RelateMeStore {
  preferences: AppPreferences;
  spaces: FamilySpace[];
  trees: FamilyTree[];
  persons: Person[];
  privateContacts: PersonPrivateContact[];
  relationships: Relationship[];
  customTemplates: CustomRelationTemplate[];
  callingNames: CallingName[];
  events: FamilyEvent[];
  memories: FamilyMemory[];
  lendingRecords: LendingRecord[];
  activeSpaceId: string;
  activeTreeId: string;
  preSyncBackups?: PreSyncBackupRecord[];
}

export interface KinshipStep {
  fromPersonId: string;
  toPersonId: string;
  relationshipId: string;
  direction: 'UP' | 'DOWN' | 'PARTNER' | 'SIBLING' | 'GUARDIAN' | 'WARD' | 'CUSTOM';
  stepLabel: string;
  biologicalStatus: BiologicalStatus;
}

export interface KinshipPathResult {
  fromPersonId: string;
  toPersonId: string;
  steps: KinshipStep[];
  canonicalKey: string;
  englishLabel: string;
  explanation: string;
}

export interface ToastMessage {
  id: string;
  message: string;
  tone: 'info' | 'success' | 'warning' | 'error';
}

export type SyncDiffStatus = 'ONLY_ON_DESKTOP' | 'ONLY_ON_IMPORT' | 'MODIFIED';

export interface SyncDiffItem {
  key: string;
  collection:
    | 'spaces'
    | 'trees'
    | 'persons'
    | 'privateContacts'
    | 'relationships'
    | 'customTemplates'
    | 'callingNames'
    | 'events'
    | 'memories'
    | 'lendingRecords';
  id: string;
  label: string;
  status: SyncDiffStatus;
  desktopRecord: unknown;
  importRecord: unknown;
  resolution: 'DESKTOP' | 'IMPORT' | 'SKIP';
}
