import { useMemo } from 'react';
import { motion } from 'motion/react';

interface HalftoneOrbitProps {
  className?: string;
}

/**
 * Signature geometric dot-matrix Halftone Orbit from the Monochrome Tactile Glass design system.
 * Uses pure SVG compositor transforms so animation runs smoothly with zero layout thrash.
 */
export function HalftoneOrbit({ className = '' }: HalftoneOrbitProps) {
  const dots = useMemo(() => {
    const items: Array<{ cx: number; cy: number; r: number; opacity: number }> = [];
    const size = 220;
    const center = size / 2;
    const step = 11;
    const maxRadius = 96;

    for (let y = 14; y <= size - 14; y += step) {
      for (let x = 14; x <= size - 14; x += step) {
        const dx = x - center;
        const dy = y - center;
        const dist = Math.hypot(dx, dy);
        if (dist <= maxRadius) {
          const t = 1 - dist / maxRadius;
          const r = 0.7 + Math.pow(t, 1.45) * 3.1;
          const opacity = 0.08 + Math.pow(t, 1.65) * 0.84;
          items.push({ cx: x, cy: y, r, opacity });
        }
      }
    }
    return items;
  }, []);

  return (
    <motion.svg
      viewBox="0 0 220 220"
      aria-hidden="true"
      className={`pointer-events-none select-none ${className}`}
      animate={{ scale: [1, 1.035, 1], opacity: [0.82, 0.96, 0.82] }}
      transition={{ duration: 7.5, repeat: Infinity, ease: 'easeInOut' }}
    >
      {dots.map((d, i) => (
        <circle key={i} cx={d.cx} cy={d.cy} r={d.r} fill="#FFFFFF" fillOpacity={d.opacity} />
      ))}
    </motion.svg>
  );
}

interface AmbientWashProps {
  mood: 'silver' | 'amber' | 'emerald' | 'sky' | 'violet';
  customHex?: string | null;
}

const MOOD_COLORS: Record<AmbientWashProps['mood'], string> = {
  silver: 'rgba(226, 232, 240, 0.055)',
  amber: 'rgba(245, 158, 11, 0.07)',
  emerald: 'rgba(16, 185, 129, 0.065)',
  sky: 'rgba(56, 189, 248, 0.07)',
  violet: 'rgba(167, 139, 250, 0.07)',
};

export function DynamicAmbientWash({ mood, customHex }: AmbientWashProps) {
  // Strictly capped at ~7% (hex 12) over #050506 so hairline borders rgba(255,255,255,0.08) stay crisp
  const glow = customHex ? `${customHex}12` : MOOD_COLORS[mood];
  return (
    <div
      aria-hidden="true"
      className="pointer-events-none fixed inset-0 overflow-hidden z-0 transition-opacity duration-700"
    >
      <motion.div
        key={customHex ?? mood}
        initial={{ opacity: 0 }}
        animate={{ opacity: 1 }}
        transition={{ duration: 0.9, ease: [0.16, 1, 0.3, 1] }}
        className="absolute -top-40 right-[-10%] w-[720px] h-[520px] rounded-full blur-[130px]"
        style={{
          background: `radial-gradient(circle at center, ${glow} 0%, transparent 72%)`,
        }}
      />
      <div
        className="absolute bottom-[-180px] left-[8%] w-[520px] h-[420px] rounded-full blur-[140px]"
        style={{
          background:
            'radial-gradient(circle at center, rgba(255,255,255,0.035) 0%, transparent 70%)',
        }}
      />
    </div>
  );
}
