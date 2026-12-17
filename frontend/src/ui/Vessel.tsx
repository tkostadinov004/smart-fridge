import { useId } from "react";
import type { Category, VesselShape } from "../api/types";

/** Съд, който се пълни според количеството. Прекъснатата линия е минимумът, при който продуктът се поръчва. */
const SHAPES: Record<VesselShape, { body: string; top: number; details: string }> = {
  CARTON: { body: "M14 36 L25 16 H55 L66 36 V106 H14 Z", top: 18, details: "M14 36 H66 M25 16 V9 H55 V16" },
  BOTTLE: { body: "M32 12 H48 V30 C48 40 61 42 61 56 V100 Q61 106 55 106 H25 Q19 106 19 100 V56 C19 42 32 40 32 30 Z", top: 20, details: "M31 12 V6 H49 V12" },
  JAR: { body: "M19 30 H61 Q67 33 67 41 V98 Q67 106 59 106 H21 Q13 106 13 98 V41 Q13 33 19 30 Z", top: 34, details: "M17 30 V20 H63 V30" },
  TRAY: { body: "M6 66 H74 L68 106 H12 Z", top: 66, details: "M11 66 C11 50 25 50 25 66 M25 66 C25 50 40 50 40 66 M40 66 C40 50 55 50 55 66 M55 66 C55 50 69 50 69 66" },
  BAG: { body: "M19 38 Q40 30 61 38 L69 99 Q69 106 61 106 H19 Q11 106 11 99 Z", top: 38, details: "M29 34 L24 20 Q40 26 56 20 L51 34" },
  BOX: { body: "M8 56 H72 V100 Q72 106 66 106 H14 Q8 106 8 100 Z", top: 56, details: "M5 56 V47 H75 V56 Z" },
};

const BOTTOM = 106;

export function Vessel({ shape, category, fill, minimum }: {
  shape: VesselShape;
  category: Category;
  fill: number;
  minimum: number | null;
}) {
  const clip = useId();
  const { body, top, details } = SHAPES[shape];
  const levelAt = (fraction: number) => BOTTOM - Math.min(1, Math.max(0, fraction)) * (BOTTOM - top);
  return (
    <svg className={`vessel fill-${category.toLowerCase().replace("_", "-")}`} viewBox="0 0 80 110" aria-hidden="true">
      <clipPath id={clip}><path d={body} /></clipPath>
      <path d={body} className="vessel-glass" />
      <g clipPath={`url(#${clip})`}>
        <rect x="0" width="80" height="110" className="vessel-fill" style={{ transform: `translateY(${levelAt(fill)}px)` }} />
      </g>
      <path d={details} className="vessel-line" />
      <path d={body} className="vessel-line" />
      {minimum !== null && <path d={`M2 ${levelAt(minimum)} H78`} className="vessel-minimum" />}
    </svg>
  );
}
