import { readdir } from 'node:fs/promises';
import { cruise, type IForbiddenRuleType, type IReporterOutput } from 'dependency-cruiser';
import { describe, expect, it } from 'vitest';

const DOMAIN = '^src/domain/';
const APPLICATION = '^src/application/';
const SERVICES = '^src/application/[^/]+[.]ts$';
const USE_CASES = '^src/application/usecase/';
const PORTS = '^src/application/port/outbound/';
const INBOUND = '^src/adapter/inbound/';
const OUTBOUND = '^src/adapter/outbound/';

const rules: IForbiddenRuleType[] = [
  {
    name: 'ARCH-002 domain depends only on the language',
    from: { path: DOMAIN },
    to: { pathNot: DOMAIN },
  },
  {
    name: 'ARCH-002 application depends only on the domain and itself',
    from: { path: APPLICATION },
    to: { pathNot: [APPLICATION, DOMAIN] },
  },
  {
    name: 'HEXA-002 inbound adapters only call use cases',
    from: { path: INBOUND },
    to: { path: [OUTBOUND, PORTS] },
  },
  {
    name: 'HEXA-003 an outbound adapter only implements a port',
    from: { path: OUTBOUND },
    to: { path: [INBOUND, USE_CASES] },
  },
  {
    name: 'HEXA-002 HEXA-003 adapters never use services',
    from: { path: '^src/adapter/' },
    to: { path: SERVICES },
  },
];

async function violations(): Promise<string[]> {
  const result: IReporterOutput = await cruise(['src'], {
    validate: true, // without it the rules are not applied, and the test passes whatever the code does
    ruleSet: { forbidden: rules.map((rule) => ({ ...rule, severity: 'error' })) },
    doNotFollow: { path: 'node_modules' },
    tsConfig: { fileName: 'tsconfig.json' },
  });
  if (typeof result.output === 'string') throw new Error('expected a cruise result, got a report');
  return result.output.summary.violations.map(
    (violation) => `${violation.rule.name}: ${violation.from} → ${violation.to}`,
  );
}

async function filesIn(folder: string): Promise<string[]> {
  return (await readdir(folder, { withFileTypes: true })).filter((entry) => entry.isFile()).map((entry) => entry.name);
}

describe('architecture', () => {
  it('should keep the dependencies of the hexagon', async () => {
    expect(await violations()).toEqual([]);
  });

  it('should name the files after their layer (HEXA-004)', async () => {
    expect((await filesIn('src/application/usecase')).filter((name) => !name.endsWith('-use-case.ts'))).toEqual([]);
    expect((await filesIn('src/application/port/outbound')).filter((name) => !name.endsWith('-port.ts'))).toEqual([]);
    expect((await filesIn('src/application')).filter((name) => !name.endsWith('-service.ts'))).toEqual([]);
  });
});
