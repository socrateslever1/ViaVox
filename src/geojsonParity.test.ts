import { readFileSync } from 'node:fs';
import { describe, expect, it } from 'vitest';

// The web bundle (public/) and the Android app (app/src/main/assets/) ship
// copies of the same Manaus boundary files. They drifted once: the web copy
// of cicoms_manaus.geojson stayed at 193 sectors after the Android copy grew
// to 195 (setor 30.1 and the São Jorge military area), so the web map missed
// two CICOM areas. Keep both copies byte-identical.
const SHARED_GEOJSON = [
  'cicoms_manaus.geojson',
  'bairros_manaus.geojson',
  'radares-manaus.geojson',
  'sedes_policiais.geojson',
];

describe('shared geojson copies', () => {
  it.each(SHARED_GEOJSON)('%s is identical in public/ and Android assets', (file) => {
    const web = readFileSync(new URL(`../public/${file}`, import.meta.url));
    const android = readFileSync(
      new URL(`../app/src/main/assets/${file}`, import.meta.url),
    );
    expect(web.equals(android)).toBe(true);
  });

  it('web CICOM boundaries cover all 195 sectors', () => {
    const data = JSON.parse(
      readFileSync(new URL('../public/cicoms_manaus.geojson', import.meta.url), 'utf8'),
    );
    const names = data.features.map(
      (feature: { properties: { name: string } }) => feature.properties.name,
    );
    expect(names).toHaveLength(195);
    expect(names.some((name: string) => name.includes('Setor 30.1'))).toBe(true);
    expect(names.some((name: string) => name.includes('Área militar do São Jorge'))).toBe(
      true,
    );
  });
});
