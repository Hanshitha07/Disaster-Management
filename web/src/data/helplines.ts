export interface HelplineEntry {
  id: string;
  label: string;
  number: string;
  category: 'national' | 'ndma' | 'state' | 'district';
  note?: string;
}

/**
 * Verified official Indian emergency & NDMA/NDRF/SDMA helpline numbers.
 * Editable by rescue admins via Firestore `config/helplines`.
 */
export const DEFAULT_VERIFIED_HELPLINES: HelplineEntry[] = [
  { id: '112', label: 'National Emergency (ERSS)', number: '112', category: 'national', note: 'Police, Fire, Ambulance & Disaster' },
  { id: '100', label: 'Police', number: '100', category: 'national' },
  { id: '101', label: 'Fire Brigade', number: '101', category: 'national' },
  { id: '108', label: 'Ambulance / Medical', number: '108', category: 'national' },
  { id: '1078', label: 'NDMA Disaster Helpline', number: '1078', category: 'ndma', note: 'National Disaster Management Authority' },
  { id: 'ndma-ctrl', label: 'NDMA Control Room', number: '+911126701728', category: 'ndma', note: '011-26701728 (24x7 Operations)' },
  { id: 'ndrf-ctrl', label: 'NDRF Control Room', number: '+919711077372', category: 'ndma', note: '011-24363260 / +91-9711077372' },
  { id: '1070', label: 'State Disaster Control Room (SDMA)', number: '1070', category: 'state', note: 'Toll-free in most Indian states' },
  { id: '1077', label: 'District Emergency Control Room (DEOC)', number: '1077', category: 'district', note: 'District Collectorate EOC' },
];
