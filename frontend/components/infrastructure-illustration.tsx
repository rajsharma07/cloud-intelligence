"use client";

export function InfrastructureIllustration() {
  return (
    <svg
      viewBox="0 0 340 270"
      fill="none"
      xmlns="http://www.w3.org/2000/svg"
      className="w-full"
      aria-hidden="true"
      role="img"
    >
      {/* Technical grid background */}
      <defs>
        <pattern id="techgrid" width="20" height="20" patternUnits="userSpaceOnUse">
          <path d="M20 0H0V20" stroke="#29354a" strokeWidth="0.6" fill="none" />
        </pattern>
      </defs>
      <rect width="340" height="270" fill="url(#techgrid)" opacity="0.6" />

      {/* Connection lines - dashed */}
      <path d="M63 48 L170 137" stroke="#6366F1" strokeWidth="1.5" opacity="0.75" strokeDasharray="5 4" />
      <path d="M277 48 L170 137" stroke="#6366F1" strokeWidth="1.5" opacity="0.75" strokeDasharray="5 4" />
      <path d="M50 137 L170 137" stroke="#6366F1" strokeWidth="1.5" opacity="0.75" strokeDasharray="5 4" />
      <path d="M290 137 L170 137" stroke="#6366F1" strokeWidth="1.5" opacity="0.75" strokeDasharray="5 4" />
      <path d="M63 228 L170 137" stroke="#6366F1" strokeWidth="1.5" opacity="0.75" strokeDasharray="5 4" />
      <path d="M277 228 L170 137" stroke="#6366F1" strokeWidth="1.5" opacity="0.75" strokeDasharray="5 4" />

      {/* Data-flow dots - respects reduced motion */}
      <g className="motion-safe-animate">
        <circle r="3" fill="#818CF8" opacity="0.9">
          <animateMotion dur="3s" repeatCount="indefinite" path="M63,48 L170,137" />
        </circle>
        <circle r="3" fill="#60A5FA" opacity="0.9">
          <animateMotion dur="3.5s" repeatCount="indefinite" path="M277,48 L170,137" />
        </circle>
        <circle r="3" fill="#34D399" opacity="0.9">
          <animateMotion dur="4s" repeatCount="indefinite" path="M50,137 L170,137" />
        </circle>
        <circle r="3" fill="#34D399" opacity="0.9">
          <animateMotion dur="3.2s" repeatCount="indefinite" path="M290,137 L170,137" />
        </circle>
        <circle r="3" fill="#818CF8" opacity="0.9">
          <animateMotion dur="3.8s" repeatCount="indefinite" path="M63,228 L170,137" />
        </circle>
        <circle r="3" fill="#A78BFA" opacity="0.9">
          <animateMotion dur="2.8s" repeatCount="indefinite" path="M277,228 L170,137" />
        </circle>
      </g>

      {/* Junction dots on connection lines */}
      <circle cx="91" cy="75" r="3" fill="#818CF8" />
      <circle cx="245" cy="75" r="3" fill="#818CF8" />
      <circle cx="100" cy="137" r="3" fill="#818CF8" />
      <circle cx="240" cy="137" r="3" fill="#818CF8" />
      <circle cx="96" cy="201" r="3" fill="#818CF8" />
      <circle cx="244" cy="201" r="3" fill="#818CF8" />

      {/* Cloud node - top left */}
      <g transform="translate(63 48)">
        <rect x="-38" y="-28" width="76" height="56" rx="9" fill="#172136" stroke="#394663" />
        <path
          d="M-12 4 Q-20 -5 -10 -8 Q-5 -21 6 -12 Q20 -12 19 1 Q19 6 12 6 H-12"
          stroke="#818CF8" strokeWidth="1.6" fill="none" strokeLinecap="round" strokeLinejoin="round"
          transform="translate(0 -6)"
        />
        <text y="20" fontSize="9" textAnchor="middle" fill="#CBD5E1" fontFamily="Inter, system-ui, sans-serif">Cloud</text>
      </g>

      {/* Kubernetes node - top right */}
      <g transform="translate(277 48)">
        <rect x="-38" y="-28" width="76" height="56" rx="9" fill="#172136" stroke="#394663" />
        <path
          d="M0 -14 L13 -7 V7 L0 14 L-13 7 V-7 Z M0 -14 V0 L13 7 M0 0 L-13 7"
          stroke="#60A5FA" strokeWidth="1.6" fill="none" strokeLinecap="round" strokeLinejoin="round"
          transform="translate(0 -6)"
        />
        <text y="20" fontSize="9" textAnchor="middle" fill="#CBD5E1" fontFamily="Inter, system-ui, sans-serif">Kubernetes</text>
      </g>

      {/* Cost node - middle left */}
      <g transform="translate(50 137)">
        <rect x="-38" y="-28" width="76" height="56" rx="9" fill="#172136" stroke="#394663" />
        <path
          d="M-13 10 V-2 H-7 V10 M-3 10 V-12 H3 V10 M7 10 V-6 H13 V10"
          stroke="#34D399" strokeWidth="1.6" fill="none" strokeLinecap="round" strokeLinejoin="round"
          transform="translate(0 -6)"
        />
        <text y="20" fontSize="9" textAnchor="middle" fill="#CBD5E1" fontFamily="Inter, system-ui, sans-serif">Cost</text>
      </g>

      {/* Performance node - middle right */}
      <g transform="translate(290 137)">
        <rect x="-38" y="-28" width="76" height="56" rx="9" fill="#172136" stroke="#394663" />
        <path
          d="M-17 0 H-9 L-3 -12 L5 12 L11 -3 H17"
          stroke="#34D399" strokeWidth="1.6" fill="none" strokeLinecap="round" strokeLinejoin="round"
          transform="translate(0 -6)"
        />
        <text y="20" fontSize="9" textAnchor="middle" fill="#CBD5E1" fontFamily="Inter, system-ui, sans-serif">Performance</text>
      </g>

      {/* Database node - bottom left */}
      <g transform="translate(63 228)">
        <rect x="-38" y="-28" width="76" height="56" rx="9" fill="#172136" stroke="#394663" />
        <path
          d="M-13 -8 A13 5 0 0 1 13 -8 A13 5 0 0 1 -13 -8 M-13 -8 V9 A13 5 0 0 0 13 9 V-8 M-13 0 A13 5 0 0 0 13 0"
          stroke="#818CF8" strokeWidth="1.6" fill="none" strokeLinecap="round" strokeLinejoin="round"
          transform="translate(0 -6)"
        />
        <text y="20" fontSize="9" textAnchor="middle" fill="#CBD5E1" fontFamily="Inter, system-ui, sans-serif">Database</text>
      </g>

      {/* GPU/AI node - bottom right */}
      <g transform="translate(277 228)">
        <rect x="-38" y="-28" width="76" height="56" rx="9" fill="#172136" stroke="#394663" />
        <path
          d="M-10 -10 H10 V10 H-10 Z M-5 -15 V-10 M5 -15 V-10 M-5 10 V15 M5 10 V15 M-15 -5 H-10 M-15 5 H-10 M10 -5 H15 M10 5 H15 M-4 -4 H4 V4 H-4 Z"
          stroke="#A78BFA" strokeWidth="1.6" fill="none" strokeLinecap="round" strokeLinejoin="round"
          transform="translate(0 -6)"
        />
        <text y="20" fontSize="9" textAnchor="middle" fill="#CBD5E1" fontFamily="Inter, system-ui, sans-serif">GPU / AI</text>
      </g>

      {/* Central Cloud Intelligence node */}
      <circle cx="170" cy="137" r="58" fill="#6366F1" opacity="0.06" />
      <rect x="119" y="98" width="102" height="78" rx="13" fill="#202448" stroke="#818CF8" strokeWidth="1.5" />
      <path
        d="M154 124 L164 114 L174 123 L187 110 M154 132 L164 122 L174 131 L187 118"
        fill="none" stroke="#A5B4FC" strokeWidth="2.5" strokeLinecap="round"
      />
      <text x="170" y="150" fill="#E0E7FF" fontSize="10" fontWeight="600" textAnchor="middle" fontFamily="Inter, system-ui, sans-serif">Cloud Intelligence</text>
      <text x="170" y="163" fill="#94A3B8" fontSize="8" textAnchor="middle" fontFamily="Inter, system-ui, sans-serif">Unified platform</text>
    </svg>
  );
}
