import rawCatalog from './kinshipCatalogData.json';

export interface SupportedLanguage {
  code: string;
  name: string;
  nativeName: string;
  group: 'Indian & Global' | 'Indian' | 'International';
  rtl?: boolean;
  priorityCore?: boolean;
}

export const SUPPORTED_LANGUAGES: SupportedLanguage[] = [
  // 13 Indian languages
  {code: 'en', name: 'English', nativeName: 'English', group: 'Indian & Global', priorityCore: true},
  {code: 'ta', name: 'Tamil', nativeName: 'தமிழ்', group: 'Indian', priorityCore: true},
  {code: 'hi', name: 'Hindi', nativeName: 'हिन्दी', group: 'Indian', priorityCore: true},
  {code: 'te', name: 'Telugu', nativeName: 'తెలుగు', group: 'Indian', priorityCore: true},
  {code: 'ml', name: 'Malayalam', nativeName: 'മലയാളം', group: 'Indian', priorityCore: true},
  {code: 'kn', name: 'Kannada', nativeName: 'ಕನ್ನಡ', group: 'Indian', priorityCore: true},
  {code: 'bn', name: 'Bengali', nativeName: 'বাংলা', group: 'Indian'},
  {code: 'mr', name: 'Marathi', nativeName: 'मराठी', group: 'Indian'},
  {code: 'gu', name: 'Gujarati', nativeName: 'ગુજરાતી', group: 'Indian'},
  {code: 'pa', name: 'Punjabi', nativeName: 'ਪੰਜਾਬੀ', group: 'Indian'},
  {code: 'or', name: 'Odia', nativeName: 'ଓଡ଼ିଆ', group: 'Indian'},
  {code: 'as', name: 'Assamese', nativeName: 'অসমীয়া', group: 'Indian'},
  {code: 'ur', name: 'Urdu', nativeName: 'اردو', group: 'Indian', rtl: true},
  // 12 International languages
  {code: 'es', name: 'Spanish', nativeName: 'Español', group: 'International'},
  {code: 'fr', name: 'French', nativeName: 'Français', group: 'International'},
  {code: 'de', name: 'German', nativeName: 'Deutsch', group: 'International'},
  {code: 'pt', name: 'Portuguese', nativeName: 'Português', group: 'International'},
  {code: 'ar', name: 'Arabic', nativeName: 'العربية', group: 'International', rtl: true},
  {code: 'zh', name: 'Chinese', nativeName: '中文', group: 'International'},
  {code: 'ja', name: 'Japanese', nativeName: '日本語', group: 'International'},
  {code: 'ko', name: 'Korean', nativeName: '한국어', group: 'International'},
  {code: 'id', name: 'Indonesian', nativeName: 'Bahasa Indonesia', group: 'International'},
  {code: 'ms', name: 'Malay', nativeName: 'Bahasa Melayu', group: 'International'},
  {code: 'ru', name: 'Russian', nativeName: 'Русский', group: 'International'},
  {code: 'it', name: 'Italian', nativeName: 'Italiano', group: 'International'},
];

export interface KinshipTermEntry {
  term: string;
  transliteration: string;
}

const CATALOG_DATA = rawCatalog as Record<string, Record<string, {t: string; tr: string}>>;

// Fallback aliases for keys computed by BFS
const KEY_ALIASES: Record<string, string[]> = {
  self: ['self'],
  mother: ['mother'],
  father: ['father'],
  wife: ['wife', 'spouse'],
  husband: ['husband', 'spouse'],
  partner: ['spouse', 'wife', 'husband'],
  daughter: ['daughter', 'child'],
  son: ['son', 'child'],
  child: ['child', 'son', 'daughter'],
  elder_sister: ['elder_sister', 'sister'],
  younger_sister: ['younger_sister', 'sister'],
  elder_brother: ['elder_brother', 'brother'],
  younger_brother: ['younger_brother', 'brother'],
  sibling: ['sibling', 'brother', 'sister'],
  paternal_grandfather: ['paternal_grandfather', 'grandfather'],
  paternal_grandmother: ['paternal_grandmother', 'grandmother'],
  maternal_grandfather: ['maternal_grandfather', 'grandfather'],
  maternal_grandmother: ['maternal_grandmother', 'grandmother'],
  maternal_uncle: ['maternal_uncle', 'uncle'],
  maternal_aunt: ['maternal_aunt', 'aunt'],
  paternal_uncle: ['paternal_uncle', 'uncle'],
  paternal_aunt: ['paternal_aunt', 'aunt'],
  cousin: ['cousin', 'parallel_cousin_male', 'cross_cousin_male'],
  grandchild: ['grandchild', 'grandson', 'granddaughter'],
  nephew_niece: ['nephew', 'niece'],
};

export function getLanguageMeta(code: string): SupportedLanguage {
  return SUPPORTED_LANGUAGES.find((l) => l.code === code) ?? SUPPORTED_LANGUAGES[0];
}

export function lookupKinshipTerm(canonicalKey: string, languageCode: string): KinshipTermEntry | null {
  const candidates = [canonicalKey, ...(KEY_ALIASES[canonicalKey] ?? [])];
  for (const key of candidates) {
    const row = CATALOG_DATA[key];
    if (row && row[languageCode]) {
      return {term: row[languageCode].t, transliteration: row[languageCode].tr};
    }
  }
  for (const key of candidates) {
    const row = CATALOG_DATA[key];
    if (row && row.en) {
      return {term: row.en.t, transliteration: row.en.tr};
    }
  }
  return null;
}

export const CATALOG_KEYS = Object.keys(CATALOG_DATA).sort();

export interface RegionalProfile {
  id: string;
  countryCode: string;
  name: string;
  primaryLanguage: string;
  description: string;
}

export const REGIONAL_PROFILES: RegionalProfile[] = [
  {
    id: 'IN-TN',
    countryCode: 'IN',
    name: 'Tamil Nadu (General)',
    primaryLanguage: 'ta',
    description: 'Standard Tamil kinship conventions (Periyappa / Chithappa / Mama)',
  },
  {
    id: 'IN-TN-KONGU',
    countryCode: 'IN',
    name: 'Tamil Nadu (Kongu / Western)',
    primaryLanguage: 'ta',
    description: 'Regional Kongu Tamil calling terms (Chinnappa / Appachi)',
  },
  {
    id: 'LK-TA',
    countryCode: 'LK',
    name: 'Sri Lankan Tamil (Jaffna)',
    primaryLanguage: 'ta',
    description: 'Jaffna Tamil kinship forms (Periyappah / Chinnappah / Ammamma)',
  },
  {
    id: 'IN-NORTH',
    countryCode: 'IN',
    name: 'North India (Hindi Belt)',
    primaryLanguage: 'hi',
    description: 'Tauji / Chachaji / Mamaji / Mausiji conventions',
  },
  {
    id: 'IN-AP-TS',
    countryCode: 'IN',
    name: 'Andhra & Telangana',
    primaryLanguage: 'te',
    description: 'Pedananna / Babai / Mamayya / Pinnamma conventions',
  },
  {
    id: 'IN-KL',
    countryCode: 'IN',
    name: 'Kerala (Malayalam)',
    primaryLanguage: 'ml',
    description: 'Valyachan / Ilayachan / Ammavan / Kochamma conventions',
  },
  {
    id: 'IN-KA',
    countryCode: 'IN',
    name: 'Karnataka (Kannada)',
    primaryLanguage: 'kn',
    description: 'Doddappa / Chikkappa / Mava / Chikkamma conventions',
  },
  {
    id: 'GLOBAL',
    countryCode: 'US',
    name: 'Global / Diaspora Neutral',
    primaryLanguage: 'en',
    description: 'Standard international kinship terms',
  },
  {
    id: 'MENA',
    countryCode: 'AE',
    name: 'Middle East / Gulf (Arabic)',
    primaryLanguage: 'ar',
    description: 'Paternal vs maternal Arabic kinship terms (Amm / Khal)',
  },
];

export function getLanguageCompleteness(languageCode: string): number {
  if (CATALOG_KEYS.length === 0) return 0;
  let count = 0;
  for (const key of CATALOG_KEYS) {
    if (CATALOG_DATA[key]?.[languageCode]) count += 1;
  }
  return Math.round((count / CATALOG_KEYS.length) * 100);
}

