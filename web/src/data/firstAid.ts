export interface FirstAidTopic {
  id: string;
  title: string;
  category: 'medical' | 'hazard';
  urgency: string;
  steps: string[];
  doNot: string[];
  source: string;
}

export const FIRST_AID_TOPICS: FirstAidTopic[] = [
  {
    id: 'cpr',
    title: 'CPR (Unresponsive & Not Breathing)',
    category: 'medical',
    urgency: 'Call 108 / 112 immediately',
    steps: [
      'Check scene safety and tap the person loudly: "Are you okay?"',
      'Look for normal breathing for no more than 10 seconds.',
      'Place heel of one hand on the center of the chest, other hand on top, arms straight.',
      'Push hard and fast: 100–120 compressions per minute (about 5 cm deep), letting chest recoil fully.',
      'Continue until medical help arrives or the person shows clear signs of life.',
    ],
    doNot: [
      'Do not leave the person alone if someone else can call 108/112.',
      'Do not stop compressions for more than 10 seconds.',
    ],
    source: 'IFRC / Indian Red Cross Society First Aid Guidelines',
  },
  {
    id: 'bleeding',
    title: 'Severe Bleeding',
    category: 'medical',
    urgency: 'Stop blood loss immediately',
    steps: [
      'Protect yourself with clean cloth or gloves if available.',
      'Press firmly and directly on the wound using a clean cloth or sterile dressing.',
      'Maintain steady direct pressure for at least 10 minutes without peeking.',
      'If blood soaks through, place a second cloth on top and keep pressing.',
      'Keep the injured person lying flat and warm until medical rescue arrives.',
    ],
    doNot: [
      'Do not remove the first soaked cloth (it disrupts clotting).',
      'Do not apply mud, ash, coffee powder, or unsterile substances.',
    ],
    source: 'WHO Emergency Care & IFRC First Aid Guidelines',
  },
  {
    id: 'fractures',
    title: 'Suspected Fracture / Broken Bone',
    category: 'medical',
    urgency: 'Immobilize — do not move unnecessarily',
    steps: [
      'Ask the person to stay still and support the injured limb gently in the position found.',
      'Pad around the limb with folded cloth or cardboard as a simple splint above and below the injury.',
      'For suspected neck or back injury, keep the head and spine completely still.',
      'Apply a cold wrapped pack over swelling if available.',
    ],
    doNot: [
      'Do not try to push a protruding bone back in or straighten a deformed limb.',
      'Do not move a person with possible spine injury unless immediate danger (fire/collapse).',
    ],
    source: 'Indian Red Cross Society / IFRC First Aid Manual',
  },
  {
    id: 'drowning',
    title: 'Drowning / Near-Drowning',
    category: 'medical',
    urgency: 'Rescue safely without entering fast current alone',
    steps: [
      'Throw a rope, bottle, or branch from shore rather than jumping into fast floodwater.',
      'Once on safe dry ground, check breathing and responsiveness.',
      'If not breathing normally, begin CPR immediately (give 5 rescue breaths first if trained, then 30:2 or hands-only compressions).',
      'If breathing, place in the recovery position on their side and keep them warm.',
    ],
    doNot: [
      'Do not press the stomach or hang the person upside down to drain water.',
      'Do not enter floodwater without buoyancy/safety line.',
    ],
    source: 'WHO Drowning Prevention & IFRC First Aid Guidelines',
  },
  {
    id: 'burns',
    title: 'Thermal or Electrical Burns',
    category: 'medical',
    urgency: 'Cool burn with clean water',
    steps: [
      'For electrical burns, ensure power source is switched off before touching the person.',
      'Cool the burned area under cool (not ice-cold) running clean water for 20 minutes.',
      'Gently remove rings, watches, or non-sticking clothing before swelling starts.',
      'Cover loosely with clean non-fluffy cloth or plastic cling film.',
    ],
    doNot: [
      'Do not apply butter, oil, toothpaste, ice, or turmeric.',
      'Do not pop blisters or peel off clothing stuck to the skin.',
    ],
    source: 'WHO Burn Care & IFRC Guidelines',
  },
  {
    id: 'snakebite',
    title: 'Snake Bite',
    category: 'medical',
    urgency: 'Hospital anti-venom is the only cure — call 108',
    steps: [
      'Keep the person calm and completely still to slow venom spread.',
      'Immobilize the bitten limb loosely with a splint at or slightly below heart level.',
      'Remove tight rings, bangles, or shoes near the bite before swelling.',
      'Transport quickly to the nearest hospital equipped with anti-snake venom (ASV).',
    ],
    doNot: [
      'Do NOT cut the wound, suck out venom, or tie a tight tourniquet.',
      'Do not waste time with herbal remedies or try to catch/kill the snake.',
    ],
    source: 'Ministry of Health & Family Welfare (MoHFW) India / WHO Snakebite Protocol',
  },
  {
    id: 'flood',
    title: 'Flood Survival',
    category: 'hazard',
    urgency: 'Move to higher ground immediately',
    steps: [
      'Move immediately to higher floors or elevated shelters before water rises.',
      'Turn off main electricity and gas valves if safe to do so.',
      'Carry drinking water, medicines, IDs, and charged phone/power bank in a waterproof bag.',
      'Drink only boiled or chlorinated water.',
    ],
    doNot: [
      'Never walk or drive through moving floodwater (15 cm can knock down an adult).',
      'Stay away from fallen power lines and flooded electrical poles.',
    ],
    source: 'NDMA (National Disaster Management Authority, India)',
  },
  {
    id: 'cyclone',
    title: 'Cyclone Survival',
    category: 'hazard',
    urgency: 'Stay indoors in a sturdy shelter',
    steps: [
      'Evacuate early when authorities issue cyclone warnings for coastal/low-lying areas.',
      'Stay inside an interior room away from glass windows and doors.',
      'Wait for official "All Clear" — the calm eye of the cyclone is followed by strong reverse winds.',
    ],
    doNot: [
      'Do not go outside during the calm eye of the storm.',
      'Do not shelter under unstable tin roofs or large trees.',
    ],
    source: 'NDMA Cyclone Safety Guidelines, India',
  },
  {
    id: 'earthquake',
    title: 'Earthquake: Drop, Cover, Hold On',
    category: 'hazard',
    urgency: 'Protect head and neck immediately',
    steps: [
      'DROP onto your hands and knees, COVER your head/neck under a sturdy table or against an interior wall, HOLD ON.',
      'If outdoors, move to an open area away from buildings, trees, and power lines.',
      'After shaking stops, evacuate via stairs and prepare for aftershocks.',
    ],
    doNot: [
      'Do not run outside during heavy shaking or use elevators.',
      'Do not light matches/lighters if you smell gas.',
    ],
    source: 'NDMA Earthquake Preparedness Guidelines, India',
  },
  {
    id: 'landslide',
    title: 'Landslide Safety',
    category: 'hazard',
    urgency: 'Move perpendicular to the slide path',
    steps: [
      'Listen for unusual cracking trees, boulders knocking, or sudden muddy stream changes.',
      'Evacuate uphill or sideways perpendicular to the debris flow path.',
      'Alert neighbours and rescue teams, especially elderly or immobile residents.',
    ],
    doNot: [
      'Do not cross flooded or debris-filled bridges and hill roads.',
      'Do not return to the slide zone until declared stable by authorities.',
    ],
    source: 'NDMA Landslide Risk Mitigation Guidelines, India',
  },
];
