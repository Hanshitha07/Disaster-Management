export type LanguageCode =
  | 'en'
  | 'te'
  | 'hi'
  | 'ta'
  | 'kn'
  | 'ml'
  | 'bn'
  | 'or'
  | 'mr';

export interface LanguageOption {
  code: LanguageCode;
  nativeName: string;
  englishName: string;
  speechLang: string;
  isBundled: boolean;
}

export const SUPPORTED_LANGUAGES: LanguageOption[] = [
  { code: 'en', nativeName: 'English', englishName: 'English', speechLang: 'en-IN', isBundled: true },
  { code: 'te', nativeName: 'తెలుగు', englishName: 'Telugu', speechLang: 'te-IN', isBundled: true },
  { code: 'hi', nativeName: 'हिन्दी', englishName: 'Hindi', speechLang: 'hi-IN', isBundled: true },
  { code: 'ta', nativeName: 'தமிழ்', englishName: 'Tamil', speechLang: 'ta-IN', isBundled: true },
  { code: 'kn', nativeName: 'ಕನ್ನಡ', englishName: 'Kannada', speechLang: 'kn-IN', isBundled: false },
  { code: 'ml', nativeName: 'മലയാളം', englishName: 'Malayalam', speechLang: 'ml-IN', isBundled: false },
  { code: 'bn', nativeName: 'বাংলা', englishName: 'Bengali', speechLang: 'bn-IN', isBundled: false },
  { code: 'or', nativeName: 'ଓଡ଼ିଆ', englishName: 'Odia', speechLang: 'or-IN', isBundled: false },
  { code: 'mr', nativeName: 'मराठी', englishName: 'Marathi', speechLang: 'mr-IN', isBundled: false },
];

export type UserRole = 'citizen' | 'rescue';

export type NetworkQuality = 'GOOD' | 'WEAK' | 'OFFLINE';

export type TextSize = 'normal' | 'large' | 'xl';

export interface EmergencyContact {
  name: string;
  phone: string;
  relation?: string;
}

export interface CitizenProfile {
  uid: string;
  name: string;
  phone: string;
  emergencyContactName: string;
  emergencyContactPhone: string;
  contacts?: EmergencyContact[];
  language: LanguageCode;
  locationSharingEnabled: boolean;
  createdAt: number;
  updatedAt: number;
}

export type RescueTeamType =
  | 'NDRF'
  | 'SDRF'
  | 'fire'
  | 'medical'
  | 'police'
  | 'NGO'
  | 'volunteer';

export type TeamCapability = 'rescue' | 'medical' | 'food' | 'boats' | 'shelter';

export type RescueMemberRole = 'admin' | 'dispatcher' | 'field_responder';

export interface LatLngPoint {
  lat: number;
  lng: number;
}

export interface CoverageArea {
  name: string;
  center: LatLngPoint;
  radiusKm: number;
  polygon?: LatLngPoint[];
}

export interface TeamInventory {
  personnelAvailable: number;
  vehiclesAvailable: number;
  medicalKits: number;
  foodPackets: number;
}

export interface RescueTeamProfile {
  id: string;
  teamName: string;
  teamType: RescueTeamType;
  area: CoverageArea;
  contactNumbers: string[];
  helplineSmsNumber: string;
  capabilities: TeamCapability[];
  personnelCount: number;
  inventory: TeamInventory;
  liveLocation?: LatLngPoint & { updatedAt: number };
  escalationMinutes: number;
  createdBy: string;
  createdAt: number;
  updatedAt: number;
}

export interface RescueUserProfile {
  uid: string;
  email: string;
  displayName: string;
  teamId: string;
  role: RescueMemberRole;
  verified: boolean;
  createdAt: number;
}

export type DisasterType =
  | 'flood'
  | 'cyclone'
  | 'earthquake'
  | 'landslide'
  | 'fire'
  | 'collapse'
  | 'other';

export type NeedType =
  | 'rescue'
  | 'medical'
  | 'food'
  | 'shelter'
  | 'other'
  | 'safe_report';

export interface PeopleCounts {
  total: number;
  children: number;
  elderly: number;
  injured: number;
  pregnant: number;
  disabled: number;
}

export interface GeoLocationData {
  lat: number | null;
  lng: number | null;
  accuracy: number | null;
  addressText: string;
  isApproximate: boolean;
  updatedAt: number;
}

export type SosStatus =
  | 'NEW'
  | 'ACCEPTED'
  | 'DISPATCHED'
  | 'ON_THE_WAY'
  | 'REACHED'
  | 'RESOLVED'
  | 'CANCELLED'
  | 'ESCALATED';

export interface SosCheckboxes {
  accepted?: { by: string; at: number };
  rescueSent?: { by: string; at: number; vehicle?: string; personnel?: number; etaMinutes?: number };
  medicalSent?: { by: string; at: number };
  foodSent?: { by: string; at: number; quantity?: number };
  shelterArranged?: { by: string; at: number; safePlaceId?: string; safePlaceName?: string };
  reached?: { by: string; at: number };
  resolved?: { by: string; at: number; note?: string; rescuedCount?: number };
  cannotReach?: { by: string; at: number; reason?: string };
}

export interface SosDocument {
  id: string;
  citizenId: string;
  citizenName: string;
  citizenPhone: string;
  isProxy: boolean;
  proxyNote?: string;
  disasterType: DisasterType;
  needs: NeedType[];
  peopleCounts: PeopleCounts;
  location: GeoLocationData;
  networkQualityAtSend: NetworkQuality;
  note: string;
  status: SosStatus;
  areaIds: string[];
  outsideCoverageArea: boolean;
  assignedTeamId?: string;
  assignedTeamName?: string;
  assignedTeamPhone?: string;
  etaMinutes?: number;
  checkboxes: SosCheckboxes;
  satelliteFloodRisk?: number;
  mergedIntoId?: string;
  createdAt: number;
  updatedAt: number;
}

export interface AppSettings {
  voiceReadout: boolean;
  voiceOnlyMode: boolean;
  textSize: TextSize;
  highContrast: boolean;
  dataSaverOverride: boolean;
  lowPowerMode: boolean;
}

export type MissingPersonStatus =
  | 'NEW'
  | 'SEARCHING'
  | 'FOUND_ALIVE'
  | 'FOUND_INJURED'
  | 'NOT_FOUND';

export interface MissingPersonReport {
  id: string;
  reporterId: string;
  reporterName: string;
  reporterPhone: string;
  personName: string;
  age: number | null;
  gender: 'female' | 'male' | 'other' | 'unknown';
  description: string;
  lastSeenPlace: string;
  lastSeenTime: string;
  location: GeoLocationData;
  photoUrl?: string;
  status: MissingPersonStatus;
  areaIds: string[];
  assignedTeamId?: string;
  assignedTeamName?: string;
  mergedIntoId?: string;
  createdAt: number;
  updatedAt: number;
}

export type SafePlaceType =
  | 'shelter'
  | 'hospital'
  | 'school'
  | 'community_hall'
  | 'fire_station'
  | 'police'
  | 'other';

export type SafePlaceStatus = 'OPEN' | 'FULL' | 'UNSAFE' | 'CLOSED';

export interface SafePlace {
  id: string;
  name: string;
  type: SafePlaceType;
  lat: number;
  lng: number;
  address: string;
  capacity: number;
  occupancy: number;
  contact: string;
  facilities: string[];
  status: SafePlaceStatus;
  teamId?: string;
  teamName?: string;
  source: 'rescue' | 'osm';
  publishedToCitizens: boolean;
  createdAt: number;
  updatedAt: number;
}

export type DangerZoneType =
  | 'flooded_road'
  | 'landslide'
  | 'collapsed_bridge'
  | 'live_wire'
  | 'fire_hazard'
  | 'other';

export interface DangerZone {
  id: string;
  title: string;
  type: DangerZoneType;
  lat: number;
  lng: number;
  radiusMeters: number;
  description: string;
  active: boolean;
  teamId: string;
  teamName: string;
  createdAt: number;
  updatedAt: number;
}

export type AlertSeverity = 'info' | 'warning' | 'critical';

export interface AlertBroadcast {
  id: string;
  title: string;
  message: string;
  translations?: Partial<Record<LanguageCode, { title: string; message: string }>>;
  severity: AlertSeverity;
  alertType: string;
  evacuationNote?: string;
  safePlaceId?: string;
  safePlaceName?: string;
  areaIds: string[];
  center?: LatLngPoint;
  radiusKm?: number;
  teamId: string;
  teamName: string;
  createdAt: number;
}

export interface ShiftHandoverNote {
  id: string;
  teamId: string;
  authorId: string;
  authorName: string;
  note: string;
  createdAt: number;
}

export interface LiveShareToken {
  id: string;
  citizenId: string;
  citizenName: string;
  lat: number | null;
  lng: number | null;
  accuracy: number | null;
  addressText: string;
  expiresAt: number;
  updatedAt: number;
}

export interface SatelliteSummarySnapshot {
  analyzedAt: number;
  mode: 'OPTICAL' | 'SAR' | 'FUSED' | 'AUTO';
  preSceneDate?: string;
  postSceneDate?: string;
  cloudCoverPct?: number;
  floodedAreaKm2?: number;
  weightOptical: number;
  weightSar: number;
  notes: string;
}
