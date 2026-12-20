import { useId } from 'react';
import type { WordmarkStyleId } from '../types/kairo';

export interface WordmarkStyleMeta {
  id: WordmarkStyleId;
  code: string;
  name: string;
  family: string;
  tagline: string;
  vibe: string;
  bestFor: string;
}

export const WORDMARK_STYLES: WordmarkStyleMeta[] = [
  {
    id: 'monolith_kinetik',
    code: '01',
    name: 'Monólito Chanfrado',
    family: 'Arquitetônico · Kinetik Cut',
    tagline: 'Blocos chanfrados em 45° com cortes diagonais sutis herdados do DNA original.',
    vibe: 'Precisão geométrica com personalidade de hardware premium',
    bestFor: 'Header OLED, splash screen e identidade principal',
  },
  {
    id: 'monolith_solid',
    code: '02',
    name: 'Monólito Sólido',
    family: 'Escultural · Sem Cortes',
    tagline: 'Mesma arquitetura chanfrada, mas contínua e maciça, sem quebras internas.',
    vibe: 'Presença monumental estilo Polestar e Teenage Engineering',
    bestFor: 'Leitura instantânea em qualquer tamanho',
  },
  {
    id: 'stencil_surgical',
    code: '03',
    name: 'Stencil Cirúrgico',
    family: 'Aeroespacial · Corte Técnico',
    tagline: 'Corte horizontal de precisão atravessando a linha média das letras.',
    vibe: 'Instrumento tático, cockpit e engenharia limpa',
    bestFor: 'App focado em produtividade de alto desempenho',
  },
  {
    id: 'industrial_wide',
    code: '04',
    name: 'Industrial Ultra-Wide',
    family: 'Extended · Automotivo',
    tagline: 'Proporção horizontal expandida (1.28×) com espaçamento largo e firme.',
    vibe: 'Design industrial alemão, Braun e supercarros elétricos',
    bestFor: 'Telas largas, desktop e barras minimalistas',
  },
  {
    id: 'architect_thin',
    code: '05',
    name: 'Arquitetônico Fino',
    family: 'Hairline · Alta Relojoaria',
    tagline: 'Traços estruturais finos e chanfrados com respiro generoso.',
    vibe: 'Mostrador de relógio suíço e estúdio de arquitetura',
    bestFor: 'Visual ultra limpo, discreto e sofisticado',
  },
  {
    id: 'monogram_clean',
    code: '06',
    name: 'Monograma + Tipografia',
    family: 'Emblema · Escala App Store',
    tagline: 'Símbolo chanfrado com a inicial à esquerda + palavra limpa e espaçada.',
    vibe: 'Marca pronta para ícone de celular, site e cartão',
    bestFor: 'Publicação na App Store, Google Play e redes sociais',
  },
  {
    id: 'halftone_kinetik',
    code: '07',
    name: 'Halftone Kinetik',
    family: 'Motion · Dot-Matrix',
    tagline: 'Monólito sólido acompanhado da matriz de pontos degradê do sistema visual.',
    vibe: 'Motion design, luz ambiente e identidade autoral',
    bestFor: 'Conectar o logo ao efeito halftone da interface',
  },
  {
    id: 'diagonal_blade',
    code: '08',
    name: 'Corte Diagonal',
    family: 'Dinâmico · Lâmina 12°',
    tagline: 'Fenda contínua inclinada atravessando o bloco inteiro em velocidade.',
    vibe: 'Energia, movimento e ação imediata',
    bestFor: 'Sensação de ritmo, treino, execução e agilidade',
  },
  {
    id: 'swiss_condensed',
    code: '09',
    name: 'Bloco Condensado',
    family: 'Editorial Suíço · Compacto',
    tagline: 'Letras altas e compactas com ritmo vertical marcante e zero excesso.',
    vibe: 'Pôster editorial suíço com alto impacto no celular',
    bestFor: 'Headers mobile estreitos e telas densas',
  },
  {
    id: 'blueprint_inline',
    code: '10',
    name: 'Contorno Técnico',
    family: 'Wireframe · CAD OLED',
    tagline: 'Traçado vazado em linha fina com miras geométricas discretas.',
    vibe: 'Planta arquitetônica e interface de comando futurista',
    bestFor: 'Fundos pretos puros e estética tech autoral',
  },
  {
    id: 'orbit_beacon',
    code: '11',
    name: 'Órbita + Wordmark',
    family: 'Símbolo Abstrato · Minimal',
    tagline: 'Ícone orbital geométrico de arco chanfrado unido à tipografia leve.',
    vibe: 'Equilíbrio entre tecnologia, calma e controle total',
    bestFor: 'Posicionamento global e produto SaaS moderno',
  },
  {
    id: 'editorial_dot',
    code: '12',
    name: 'Assinatura Editorial',
    family: 'Bricolage · Ponto Focal',
    tagline: 'Tipografia contemporânea firme finalizada com um losango chanfrado.',
    vibe: 'Direto, memorável e atemporal (estilo estúdio criativo)',
    bestFor: 'Marca versátil para app pessoal que vira empresa',
  },
];

interface GlyphDef {
  w: number;
  paths: Array<{ d: string; evenodd?: boolean }>;
  kinetikCut?: string;
}

const MONOLITH_GLYPHS: Record<string, GlyphDef> = {
  A: {
    w: 46,
    paths: [
      { d: 'M18 10 H28 L46 54 H35.5 L23 21.5 L10.5 54 H0 L18 10 Z' },
      { d: 'M13.2 38.2 H32.8 L35.6 45.6 H10.4 Z' },
    ],
    kinetikCut: 'M11 36.2 H35 V38.5 H11 Z',
  },
  B: {
    w: 42,
    paths: [
      {
        d: 'M0 10 H30 L40 17.5 V26 L33.5 31.2 L42 37.5 V46 L31 54 H0 Z M9.5 18 V28 H26 L30.5 24.8 V21 L26 18 Z M9.5 35.5 V46 H27.5 L32.5 42.5 V38.5 L27.5 35.5 Z',
        evenodd: true,
      },
    ],
    kinetikCut: 'M9.5 29.8 H22 V33.2 H9.5 Z',
  },
  C: {
    w: 42,
    paths: [
      { d: 'M11 10 H42 V18.5 H15 L9.5 24 V40 L15 45.5 H42 V54 H11 L0 43 V21 Z' },
    ],
    kinetikCut: 'M32 8 L38 8 L34 20 H28 Z',
  },
  D: {
    w: 44,
    paths: [
      {
        d: 'M0 10 H31 L44 22 V42 L31 54 H0 Z M9.5 18.5 V45.5 H27.5 L34.5 39 V25 L27.5 18.5 Z',
        evenodd: true,
      },
    ],
    kinetikCut: 'M9.5 10 H13.5 V54 H9.5 Z',
  },
  E: {
    w: 38,
    paths: [
      { d: 'M0 10 H38 L34.5 18.5 H9.5 V28 H32 V36 H9.5 V45.5 H38 V54 H0 Z' },
    ],
    kinetikCut: 'M9.5 26.5 H13.5 V37.5 H9.5 Z',
  },
  F: {
    w: 36,
    paths: [{ d: 'M0 10 H36 L32.5 18.5 H9.5 V28 H30 V36 H9.5 V54 H0 Z' }],
    kinetikCut: 'M9.5 26.5 H13.5 V37.5 H9.5 Z',
  },
  G: {
    w: 44,
    paths: [
      {
        d: 'M11 10 H42 V18.5 H15 L9.5 24 V40 L15 45.5 H34.5 V36 H22 V28 H44 V44 L34 54 H11 L0 43 V21 Z',
      },
    ],
    kinetikCut: 'M32 8 L38 8 L34 20 H28 Z',
  },
  H: {
    w: 44,
    paths: [
      { d: 'M0 10 H9.5 V27.5 H34.5 V10 H44 V54 H34.5 V36 H9.5 V54 H0 Z' },
    ],
    kinetikCut: 'M9.5 26 H13.5 V37.5 H9.5 Z',
  },
  I: {
    w: 14,
    paths: [{ d: 'M2 10 H11.5 V54 H2 Z' }],
    kinetikCut: 'M1 54 L12.5 46.5 V55 H1 Z',
  },
  J: {
    w: 36,
    paths: [
      {
        d: 'M26.5 10 H36 V43 L25 54 H9 L0 45 V38 H9.5 V43 L12.5 45.5 H22 L26.5 41 V10 Z',
      },
    ],
  },
  K: {
    w: 46,
    paths: [
      { d: 'M0 10 H9.5 V54 H0 Z' },
      { d: 'M34 10 H46 L21.5 34 H9.5 V25.5 L34 10 Z' },
      { d: 'M22 33 L30.5 28.5 L46 54 H34 L22 33 Z' },
    ],
    kinetikCut: 'M9.5 24 H13.2 V36 H9.5 Z M21 34.5 L31.5 26.8 L34 29.8 L23.5 37.5 Z',
  },
  L: {
    w: 36,
    paths: [{ d: 'M0 10 H9.5 V45.5 H36 V54 H0 Z' }],
    kinetikCut: 'M9.5 44 H13.5 V55 H9.5 Z',
  },
  M: {
    w: 52,
    paths: [
      {
        d: 'M0 10 H11 L26 33 L41 10 H52 V54 H42.5 V25.5 L29 45.5 H23 L9.5 25.5 V54 H0 Z',
      },
    ],
  },
  N: {
    w: 44,
    paths: [
      { d: 'M0 10 H10.5 L34.5 40.5 V10 H44 V54 H33.5 L9.5 23.5 V54 H0 Z' },
    ],
    kinetikCut: 'M9.5 21 L12.5 25 V55 H9.5 Z',
  },
  O: {
    w: 46,
    paths: [
      {
        d: 'M11 10 H35 L46 21 V43 L35 54 H11 L0 43 V21 Z M15 18.5 L9.5 24 V40 L15 45.5 H31 L36.5 40 V24 L31 18.5 Z',
        evenodd: true,
      },
    ],
    kinetikCut: 'M28 8 L35 8 L30.5 21 H23.5 Z',
  },
  P: {
    w: 42,
    paths: [
      {
        d: 'M0 10 H31 L42 18.5 V31 L31 39 H9.5 V54 H0 Z M9.5 18.5 V30.5 H27.5 L32.5 27 V22 L27.5 18.5 Z',
        evenodd: true,
      },
    ],
    kinetikCut: 'M9.5 10 H13.2 V39 H9.5 Z',
  },
  Q: {
    w: 48,
    paths: [
      {
        d: 'M11 10 H35 L46 21 V43 L35 54 H11 L0 43 V21 Z M15 18.5 L9.5 24 V40 L15 45.5 H31 L36.5 40 V24 L31 18.5 Z',
        evenodd: true,
      },
      { d: 'M29 40 H39.5 L48 54 H37.5 Z' },
    ],
    kinetikCut: 'M28 8 L35 8 L30.5 21 H23.5 Z',
  },
  R: {
    w: 44,
    paths: [
      { d: 'M0 10 H9.5 V54 H0 Z' },
      {
        d: 'M9.5 10 H31 L42 18.5 V30.5 L32 38 H9.5 V29.5 H28 L32.5 26.2 V21.8 L28 18.5 H9.5 Z',
      },
      { d: 'M23.5 38 H34.8 L44 54 H32.5 L23.5 38 Z' },
    ],
    kinetikCut: 'M9.5 10 H13.2 V38 H9.5 Z M21 37.2 H36 V40.5 H21 Z',
  },
  S: {
    w: 42,
    paths: [
      {
        d: 'M10 10 H40 V18.5 H13.5 L9.5 22 V25.2 L13 27.8 H33 L42 35 V44 L32 54 H0 V45.5 H28.5 L32.5 42 V38.2 L29 35.8 H9 L0 28.5 V20 Z',
      },
    ],
  },
  T: {
    w: 40,
    paths: [{ d: 'M0 10 H40 V18.5 H24.8 V54 H15.2 V18.5 H0 Z' }],
    kinetikCut: 'M14 18.5 H26 V21.8 H14 Z',
  },
  U: {
    w: 44,
    paths: [
      { d: 'M0 10 H9.5 V40 L15 45.5 H29 L34.5 40 V10 H44 V43 L33 54 H11 L0 43 Z' },
    ],
  },
  V: {
    w: 46,
    paths: [{ d: 'M0 10 H10.8 L23 42.5 L35.2 10 H46 L28.2 54 H17.8 Z' }],
  },
  W: {
    w: 56,
    paths: [
      {
        d: 'M0 10 H10 L17.5 40.5 L24.5 18 H31.5 L38.5 40.5 L46 10 H56 L44.5 54 H34.5 L28 31.5 L21.5 54 H11.5 Z',
      },
    ],
  },
  X: {
    w: 44,
    paths: [
      {
        d: 'M0 10 H11.5 L22 25.5 L32.5 10 H44 L28 32 L44 54 H32.5 L22 38.5 L11.5 54 H0 L16 32 Z',
      },
    ],
    kinetikCut: 'M16 30.5 H28 V33.5 H16 Z',
  },
  Y: {
    w: 44,
    paths: [{ d: 'M0 10 H11 L22 27.5 L33 10 H44 L26.8 36 V54 H17.2 V36 Z' }],
  },
  Z: {
    w: 42,
    paths: [
      { d: 'M0 10 H42 V18.5 L13.5 45.5 H42 V54 H0 V45.5 L28.5 18.5 H0 Z' },
    ],
    kinetikCut: 'M24 18.5 L31 18.5 L26 23.5 H19 Z',
  },
  '0': {
    w: 42,
    paths: [
      {
        d: 'M10 10 H32 L42 20 V44 L32 54 H10 L0 44 V20 Z M14 18.5 L9.5 23 V41 L14 45.5 H28 L32.5 41 V23 L28 18.5 Z',
        evenodd: true,
      },
    ],
  },
  '1': {
    w: 24,
    paths: [{ d: 'M4 18 L14 10 H21 V54 H11.5 V20 L4 25 Z' }],
  },
  '2': {
    w: 40,
    paths: [
      {
        d: 'M2 10 H32 L40 18 V30 L14 45.5 H40 V54 H0 V43.5 L30.5 26 V20.5 L27.5 18.5 H2 Z',
      },
    ],
  },
  '3': {
    w: 40,
    paths: [
      {
        d: 'M2 10 H32 L40 18 V27 L34 32 L40 37 V46 L32 54 H2 V45.5 H28 L30.5 43 V38.5 L27.5 36 H14 V28 H27.5 L30.5 25.5 V21 L28 18.5 H2 Z',
      },
    ],
  },
  '4': {
    w: 42,
    paths: [{ d: 'M24 10 H35 V37 H42 V45 H35 V54 H25.5 V45 H0 V37 L24 10 Z M25.5 21 L11.5 37 H25.5 Z', evenodd: true }],
  },
  '5': {
    w: 40,
    paths: [
      {
        d: 'M2 10 H38 V18.5 H11.5 V27 H31 L40 35 V45 L31 54 H2 V45.5 H27.5 L30.5 42.5 V37.5 L27.5 35 H2 Z',
      },
    ],
  },
  '6': {
    w: 42,
    paths: [
      {
        d: 'M11 10 H38 V18.5 H14 L9.5 23 V28 H32 L42 36 V45 L32 54 H11 L0 44 V20 Z M9.5 36 V42 L13.5 45.5 H28.5 L32.5 42 V38.5 L28.5 36 Z',
        evenodd: true,
      },
    ],
  },
  '7': {
    w: 40,
    paths: [{ d: 'M0 10 H40 V18.5 L20 54 H9.5 L29.5 18.5 H0 Z' }],
  },
  '8': {
    w: 42,
    paths: [
      {
        d: 'M10 10 H32 L42 18 V27 L35 32 L42 37 V46 L32 54 H10 L0 46 V37 L7 32 L0 27 V18 Z M13.5 18 L9.5 21 V25.5 L13.5 28 H28.5 L32.5 25.5 V21 L28.5 18 Z M13.5 35.5 L9.5 38.5 V43 L13.5 46 H28.5 L32.5 43 V38.5 L28.5 35.5 Z',
        evenodd: true,
      },
    ],
  },
  '9': {
    w: 42,
    paths: [
      {
        d: 'M10 10 H31 L42 20 V44 L31 54 H4 V45.5 H28 L32.5 41 V36 H10 L0 28 V19 Z M13.5 18.5 L9.5 21.5 V25.5 L13.5 28 H32.5 V22 L28.5 18.5 Z',
        evenodd: true,
      },
    ],
  },
  '-': {
    w: 22,
    paths: [{ d: 'M2 28 H20 V36 H2 Z' }],
  },
  ' ': {
    w: 20,
    paths: [],
  },
};

interface ThinGlyphDef {
  w: number;
  d: string;
}

const THIN_GLYPHS: Record<string, ThinGlyphDef> = {
  A: { w: 42, d: 'M2 53 L21 11 L40 53 M10 38 H32' },
  B: { w: 38, d: 'M4 53 V11 H26 L34 17 V25 L26 31 H4 M26 31 L36 37 V46 L27 53 H4' },
  C: { w: 38, d: 'M36 11 H12 L3 20 V44 L12 53 H36' },
  D: { w: 40, d: 'M4 11 H27 L38 22 V42 L27 53 H4 Z' },
  E: { w: 34, d: 'M34 11 H4 V53 H34 M4 31 H28' },
  F: { w: 32, d: 'M32 11 H4 V53 M4 31 H26' },
  G: { w: 40, d: 'M36 11 H12 L3 20 V44 L12 53 H30 L38 45 V33 H22' },
  H: { w: 38, d: 'M4 11 V53 M34 11 V53 M4 31 H34' },
  I: { w: 12, d: 'M6 11 V53' },
  J: { w: 32, d: 'M28 11 V44 L20 53 H10 L3 46 V40' },
  K: { w: 40, d: 'M4 11 V53 M36 11 L8 33 M19 25 L38 53' },
  L: { w: 32, d: 'M4 11 V53 H32' },
  M: { w: 46, d: 'M4 53 V11 L23 37 L42 11 V53' },
  N: { w: 38, d: 'M4 53 V11 L34 53 V11' },
  O: { w: 42, d: 'M12 11 H30 L40 21 V43 L30 53 H12 L2 43 V21 Z' },
  P: { w: 36, d: 'M4 53 V11 H26 L34 18 V28 L26 35 H4' },
  Q: { w: 44, d: 'M12 11 H30 L40 21 V43 L30 53 H12 L2 43 V21 Z M28 41 L42 54' },
  R: { w: 38, d: 'M4 53 V11 H26 L34 18 V27 L26 34 H4 M22 34 L36 53' },
  S: { w: 38, d: 'M35 11 H11 L4 18 V25 L11 31 H27 L35 37 V46 L27 53 H3' },
  T: { w: 36, d: 'M2 11 H34 M18 11 V53' },
  U: { w: 38, d: 'M4 11 V44 L13 53 H25 L34 44 V11' },
  V: { w: 40, d: 'M2 11 L20 53 L38 11' },
  W: { w: 50, d: 'M2 11 L13 53 L25 22 L37 53 L48 11' },
  X: { w: 38, d: 'M3 11 L35 53 M35 11 L3 53' },
  Y: { w: 38, d: 'M2 11 L19 33 L36 11 M19 33 V53' },
  Z: { w: 36, d: 'M3 11 H33 L3 53 H33' },
  '-': { w: 20, d: 'M3 32 H17' },
  ' ': { w: 18, d: '' },
};

function sanitizeWord(raw: string): string {
  const clean = raw
    .normalize('NFD')
    .replace(/[\u0300-\u036f]/g, '')
    .trim()
    .toUpperCase()
    .replace(/[^A-Z0-9 -]/g, '');
  return (clean || 'KAIRO').slice(0, 12);
}

interface PositionedGlyph {
  char: string;
  x: number;
  glyph: GlyphDef;
}

function layoutMonolithChars(word: string, letterGap: number): {
  items: PositionedGlyph[];
  totalWidth: number;
} {
  let cursor = 6;
  const items: PositionedGlyph[] = [];
  for (let i = 0; i < word.length; i++) {
    const ch = word[i];
    const glyph = MONOLITH_GLYPHS[ch] ?? MONOLITH_GLYPHS[' '];
    items.push({ char: ch, x: cursor, glyph });
    cursor += glyph.w + (i < word.length - 1 ? letterGap : 0);
  }
  return { items, totalWidth: Math.max(cursor + 6, 40) };
}

/**
 * Standalone 1:1 geometric monogram emblem (for app icons, favicons & style 06/11 lockups).
 */
export function KairoMonogramMark({
  name = 'NOTYR',
  variant = 'prism',
  size = 40,
  className = '',
}: {
  name?: string;
  variant?: 'prism' | 'orbit' | 'halftone';
  size?: number;
  className?: string;
}) {
  const word = sanitizeWord(name);
  const initial = word.replace(/[^A-Z0-9]/g, '')[0] || 'N';
  const glyph = MONOLITH_GLYPHS[initial] ?? MONOLITH_GLYPHS.N;
  const maskId = useId();
  const useNexusN1 = initial === 'N';

  if (variant === 'orbit') {
    return (
      <svg
        width={size}
        height={size}
        viewBox="0 0 64 64"
        fill="none"
        xmlns="http://www.w3.org/2000/svg"
        className={`shrink-0 ${className}`}
        aria-hidden="true"
      >
        <path
          d="M16 10 H48 L56 18 V46 L48 54 H16 L8 46 V18 Z"
          stroke="currentColor"
          strokeWidth="3.2"
        />
        <path
          d="M22 32 A10 10 0 1 1 42 32"
          stroke="currentColor"
          strokeWidth="4.2"
          strokeLinecap="square"
        />
        <path d="M18 40 H46" stroke="currentColor" strokeWidth="3.5" />
        <rect x="29.5" y="29.5" width="5" height="5" transform="rotate(45 32 32)" fill="currentColor" />
      </svg>
    );
  }

  if (variant === 'halftone') {
    return (
      <svg
        width={size}
        height={size}
        viewBox="0 0 64 64"
        fill="none"
        xmlns="http://www.w3.org/2000/svg"
        className={`shrink-0 ${className}`}
        aria-hidden="true"
      >
        <path
          d="M16 8 H48 L56 16 V48 L48 56 H16 L8 48 V16 Z"
          stroke="currentColor"
          strokeWidth="2.5"
          strokeOpacity="0.45"
        />
        <g transform={`translate(${32 - glyph.w * 0.24}, 14) scale(0.48)`}>
          {glyph.paths.map((p, idx) => (
            <path
              key={idx}
              d={p.d}
              fill="currentColor"
              fillRule={p.evenodd ? 'evenodd' : undefined}
              clipRule={p.evenodd ? 'evenodd' : undefined}
            />
          ))}
        </g>
        <circle cx="44" cy="44" r="3" fill="currentColor" />
        <circle cx="51" cy="44" r="1.9" fill="currentColor" fillOpacity="0.55" />
        <circle cx="44" cy="51" r="1.9" fill="currentColor" fillOpacity="0.55" />
      </svg>
    );
  }

  // Default: Chamfered Architectural Prism with Initial
  return (
    <svg
      width={size}
      height={size}
      viewBox="0 0 64 64"
      fill="none"
      xmlns="http://www.w3.org/2000/svg"
      className={`shrink-0 ${className}`}
      aria-hidden="true"
    >
      <defs>
        <mask id={maskId}>
          <rect width="64" height="64" fill="white" />
          <path d="M40 4 L52 4 L45 18 H35 Z" fill="black" />
        </mask>
      </defs>
      <path
        d="M16 7 H48 L57 16 V48 L48 57 H16 L7 48 V16 Z"
        stroke="currentColor"
        strokeWidth="4.2"
        mask={`url(#${maskId})`}
      />
      {useNexusN1 ? (
        <g transform="translate(13.5, 14.5) scale(0.55)">
          <path
            d="M12 54 V17 L19 10 H24.8 L44.8 38.6 H46.5 V13.5 L56 10 V47 L49 54 H43.2 L23.2 25.4 H21.5 V50.5 Z"
            fill="currentColor"
          />
        </g>
      ) : (
        <g transform={`translate(${32 - glyph.w * 0.27}, 14.5) scale(0.54)`}>
          {glyph.paths.map((p, idx) => (
            <path
              key={idx}
              d={p.d}
              fill="currentColor"
              fillRule={p.evenodd ? 'evenodd' : undefined}
              clipRule={p.evenodd ? 'evenodd' : undefined}
            />
          ))}
        </g>
      )}
    </svg>
  );
}

interface KairoWordmarkProps {
  name?: string;
  styleVariant?: WordmarkStyleId;
  height?: number;
  className?: string;
}

/**
 * Multi-style architectural geometric vector wordmark engine.
 * Supports 12 enumerated prototypes across any brand name on both OLED dark & light surfaces.
 */
export function KairoWordmark({
  name = 'NOTYR',
  styleVariant = 'monolith_kinetik',
  height = 20,
  className = '',
}: KairoWordmarkProps) {
  const word = sanitizeWord(name);
  const maskId = useId();

  // Bespoke signature NOTYR Monolith with selective NEXUS-heritage Kinetik Cuts
  if (styleVariant === 'monolith_kinetik' && word === 'NOTYR') {
    const vbWidth = 310;
    const width = Math.round(height * (vbWidth / 64));
    return (
      <svg
        width={width}
        height={height}
        viewBox="0 0 310 64"
        fill="none"
        xmlns="http://www.w3.org/2000/svg"
        aria-label="NOTYR"
        className={`shrink-0 ${className}`}
      >
        <defs>
          <mask id={maskId}>
            <rect width="310" height="64" fill="white" />
            {/* Selective diagonal Kinetik notch on O top-right */}
            <path d="M104 8 L111.5 8 L107 20.5 H99.5 Z" fill="black" />
          </mask>
        </defs>

        {/* N — Iconic Chamfered Monolith inherited directly from NEXUS N-1 */}
        <path
          d="M12 54 V17 L19 10 H24.8 L44.8 38.6 H46.5 V13.5 L56 10 V47 L49 54 H43.2 L23.2 25.4 H21.5 V50.5 Z"
          fill="currentColor"
        />

        {/* O — Geometric Squircle with selective top-right Kinetik notch */}
        <path
          d="M84 10 H108 Q120 10 120 22 V42 Q120 54 108 54 H84 Q72 54 72 42 V22 Q72 10 84 10 Z M86 18.5 Q81.5 18.5 81.5 23 V41 Q81.5 45.5 86 45.5 H106 Q110.5 45.5 110.5 41 V23 Q110.5 18.5 106 18.5 Z"
          fillRule="evenodd"
          clipRule="evenodd"
          fill="currentColor"
          mask={`url(#${maskId})`}
        />

        {/* T — Angled tip bar + 3.5u surgical Kinetik separation above stem */}
        <path d="M134 10 H178 L174.5 18.5 H134 Z" fill="currentColor" />
        <path d="M151.2 22 H160.8 V50.5 L151.2 54 Z" fill="currentColor" />

        {/* Y — Continuous monolith spine + detached right upper arm (NEXUS X heritage) */}
        <path d="M190 10 H201.5 L218 33.5 V54 H208.2 V35.2 L190 10 Z" fill="currentColor" />
        <path d="M224.5 10 H236 L223.8 27.6 L218.2 20.4 Z" fill="currentColor" />

        {/* R — Separated stem + smooth 12u bowl + crisp stepped leg */}
        <path d="M250 10 H259.5 V54 H250 Z" fill="currentColor" />
        <path
          d="M263 10 H283 Q296 10 296 22 V25 Q296 36.5 283 36.5 H263 V28 H282 Q286.5 28 286.5 24 V22.5 Q286.5 18.5 282 18.5 H263 Z"
          fill="currentColor"
        />
        <path d="M275.5 40 H286.5 L298 54 H286 Z" fill="currentColor" />
      </svg>
    );
  }

  // Style 06: Monograma + Tipografia Limpa
  if (styleVariant === 'monogram_clean') {
    const iconSize = Math.round(height * 1.18);
    return (
      <span
        className={`inline-flex items-center shrink-0 whitespace-nowrap select-none ${className}`}
        style={{ gap: `${Math.max(6, Math.round(height * 0.42))}px` }}
        aria-label={word}
      >
        <KairoMonogramMark name={word} variant="prism" size={iconSize} />
        <span
          className="font-display font-bold uppercase tracking-[0.22em]"
          style={{ fontSize: `${Math.round(height * 0.88)}px`, lineHeight: 1 }}
        >
          {word}
        </span>
      </span>
    );
  }

  // Style 11: Órbita + Wordmark
  if (styleVariant === 'orbit_beacon') {
    const iconSize = Math.round(height * 1.16);
    return (
      <span
        className={`inline-flex items-center shrink-0 whitespace-nowrap select-none ${className}`}
        style={{ gap: `${Math.max(6, Math.round(height * 0.44))}px` }}
        aria-label={word}
      >
        <KairoMonogramMark name={word} variant="orbit" size={iconSize} />
        <span
          className="font-sans font-medium uppercase tracking-[0.28em]"
          style={{ fontSize: `${Math.round(height * 0.8)}px`, lineHeight: 1 }}
        >
          {word}
        </span>
      </span>
    );
  }

  // Style 12: Assinatura Editorial (Bricolage Tight + Chamfered Diamond Focal Point)
  if (styleVariant === 'editorial_dot') {
    const dotSize = Math.max(5, Math.round(height * 0.28));
    return (
      <span
        className={`inline-flex items-baseline shrink-0 whitespace-nowrap select-none ${className}`}
        style={{ gap: `${Math.max(3, Math.round(height * 0.16))}px` }}
        aria-label={word}
      >
        <span
          className="font-display font-bold uppercase tracking-[0.06em]"
          style={{ fontSize: `${Math.round(height * 1.06)}px`, lineHeight: 0.95 }}
        >
          {word}
        </span>
        <svg
          width={dotSize}
          height={dotSize}
          viewBox="0 0 12 12"
          fill="none"
          aria-hidden="true"
          className="shrink-0"
        >
          <rect x="6" y="0.5" width="7.7" height="7.7" transform="rotate(45 6 0.5)" fill="currentColor" />
        </svg>
      </span>
    );
  }

  // Style 05: Arquitetônico Fino (Hairline Skeletal Vector)
  if (styleVariant === 'architect_thin') {
    let cursor = 6;
    const gap = 17;
    const items: Array<{ x: number; d: string }> = [];
    for (let i = 0; i < word.length; i++) {
      const ch = word[i];
      const def = THIN_GLYPHS[ch] ?? THIN_GLYPHS[' '];
      items.push({ x: cursor, d: def.d });
      cursor += def.w + (i < word.length - 1 ? gap : 0);
    }
    const vbWidth = Math.max(cursor + 6, 40);
    const width = Math.round(height * (vbWidth / 64));

    return (
      <svg
        width={width}
        height={height}
        viewBox={`0 0 ${vbWidth} 64`}
        fill="none"
        xmlns="http://www.w3.org/2000/svg"
        aria-label={word}
        className={`shrink-0 ${className}`}
      >
        {items.map((item, idx) =>
          item.d ? (
            <path
              key={idx}
              d={item.d}
              transform={`translate(${item.x}, 0)`}
              stroke="currentColor"
              strokeWidth="3.4"
              strokeLinecap="square"
              strokeLinejoin="bevel"
            />
          ) : null
        )}
      </svg>
    );
  }

  // Monolith-based vector families (01, 02, 03, 04, 07, 08, 09, 10)
  const scaleX =
    styleVariant === 'industrial_wide'
      ? 1.28
      : styleVariant === 'swiss_condensed'
        ? 0.78
        : 1;
  const letterGap =
    styleVariant === 'industrial_wide'
      ? 16
      : styleVariant === 'swiss_condensed'
        ? 8.5
        : styleVariant === 'blueprint_inline'
          ? 14
          : 12;

  const { items, totalWidth } = layoutMonolithChars(word, letterGap);
  const halftoneExtra = styleVariant === 'halftone_kinetik' ? 36 : 0;
  const blueprintPad = styleVariant === 'blueprint_inline' ? 14 : 0;
  const vbWidth = Math.round(totalWidth * scaleX) + halftoneExtra + blueprintPad;
  const width = Math.round(height * (vbWidth / 64));

  const useKinetikMask = styleVariant === 'monolith_kinetik';
  const useStencilMask = styleVariant === 'stencil_surgical';
  const useBladeMask = styleVariant === 'diagonal_blade';
  const needsMask = useKinetikMask || useStencilMask || useBladeMask;

  return (
    <svg
      width={width}
      height={height}
      viewBox={`0 0 ${vbWidth} 64`}
      fill="none"
      xmlns="http://www.w3.org/2000/svg"
      aria-label={word}
      className={`shrink-0 ${className}`}
    >
      {needsMask && (
        <defs>
          <mask id={maskId}>
            <rect x="-20" y="-20" width={vbWidth + 40} height="104" fill="white" />
            {useKinetikMask &&
              items.map((item, idx) =>
                item.glyph.kinetikCut ? (
                  <path
                    key={idx}
                    d={item.glyph.kinetikCut}
                    transform={`translate(${item.x}, 0)`}
                    fill="black"
                  />
                ) : null
              )}
            {useStencilMask && (
              <>
                <rect x="0" y="29.6" width={vbWidth} height="3.2" fill="black" />
                {items.map((item, idx) => (
                  <rect
                    key={idx}
                    x={item.x + item.glyph.w * 0.44}
                    y="8"
                    width="2.6"
                    height="12"
                    fill="black"
                  />
                ))}
              </>
            )}
            {useBladeMask && (
              <path
                d={`M -10 42 L ${vbWidth + 10} 21 L ${vbWidth + 10} 25.4 L -10 46.4 Z`}
                fill="black"
              />
            )}
          </mask>
        </defs>
      )}

      {/* Blueprint CAD registration hairlines for style 10 */}
      {styleVariant === 'blueprint_inline' && (
        <g stroke="currentColor" strokeWidth="1.2" strokeOpacity="0.45">
          <path d="M2 14 V6 H10" />
          <path d={`M${vbWidth - 10} 6 H${vbWidth - 2} V14`} />
          <path d="M2 50 V58 H10" />
          <path d={`M${vbWidth - 10} 58 H${vbWidth - 2} V50`} />
        </g>
      )}

      <g
        transform={`translate(${blueprintPad / 2}, 0) scale(${scaleX}, 1)`}
        mask={needsMask ? `url(#${maskId})` : undefined}
      >
        {items.map((item, idx) => (
          <g key={idx} transform={`translate(${item.x}, 0)`}>
            {item.glyph.paths.map((p, pIdx) => (
              <path
                key={pIdx}
                d={p.d}
                fill={styleVariant === 'blueprint_inline' ? 'none' : 'currentColor'}
                stroke={styleVariant === 'blueprint_inline' ? 'currentColor' : undefined}
                strokeWidth={styleVariant === 'blueprint_inline' ? '2.15' : undefined}
                strokeLinejoin={styleVariant === 'blueprint_inline' ? 'bevel' : undefined}
                fillRule={p.evenodd ? 'evenodd' : undefined}
                clipRule={p.evenodd ? 'evenodd' : undefined}
              />
            ))}
          </g>
        ))}
      </g>

      {/* Style 07: Graduated Halftone Dot-Matrix Cluster */}
      {styleVariant === 'halftone_kinetik' && (
        <g transform={`translate(${Math.round(totalWidth * scaleX) + 6}, 14)`} fill="currentColor">
          {/* Column 1 (strongest) */}
          <circle cx="4" cy="4" r="3.4" />
          <circle cx="4" cy="18" r="3.4" />
          <circle cx="4" cy="32" r="3.4" />
          {/* Column 2 (mid) */}
          <circle cx="15" cy="4" r="2.4" fillOpacity="0.72" />
          <circle cx="15" cy="18" r="2.4" fillOpacity="0.72" />
          <circle cx="15" cy="32" r="2.4" fillOpacity="0.72" />
          {/* Column 3 (fade) */}
          <circle cx="25" cy="4" r="1.45" fillOpacity="0.38" />
          <circle cx="25" cy="18" r="1.45" fillOpacity="0.38" />
          <circle cx="25" cy="32" r="1.45" fillOpacity="0.38" />
        </g>
      )}
    </svg>
  );
}
