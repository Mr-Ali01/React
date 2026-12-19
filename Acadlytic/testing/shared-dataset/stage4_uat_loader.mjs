import cp from 'node:child_process';
import fs from 'node:fs';
import path from 'node:path';

const args = process.argv.slice(2);
const getArg = (name, def) => {
  const idx = args.indexOf(name);
  return idx >= 0 && args[idx + 1] ? args[idx + 1] : def;
};

const host = getArg('--host', '127.0.0.1');
const port = Number(getArg('--port', '33371'));
const schema = getArg('--schema', 'acadlytic_stage4_uat');
const expectedDatadirSubstr = 'acadlytic-71-81';

export function assertSafeIsolatedTarget(targetHost, targetPort, targetSchema, actualDatadir, actualVersion) {
  if (targetPort === 3306) {
    throw new Error('BLOCKED: Refusing to target persistent MySQL port 3306.');
  }
  if (targetHost !== '127.0.0.1' && targetHost !== 'localhost') {
    throw new Error(`BLOCKED: Refusing non-loopback host ${targetHost}.`);
  }
  if (targetSchema.toLowerCase() === 'acadlytic') {
    throw new Error('BLOCKED: Refusing to target persistent schema "acadlytic".');
  }
  if (!actualVersion.startsWith('8.4.0')) {
    throw new Error(`BLOCKED: Expected MySQL 8.4.0, got ${actualVersion}.`);
  }
  if (!actualDatadir.toLowerCase().includes(expectedDatadirSubstr)) {
    throw new Error(`BLOCKED: Non-disposable datadir "${actualDatadir}" rejected.`);
  }
}

const mysqlBin = 'C:/Program Files/MySQL/MySQL Server 8.4/bin/mysql.exe';
if (!fs.existsSync(mysqlBin)) {
  throw new Error(`MySQL client not found at ${mysqlBin}`);
}

const query = (sql, db) =>
  cp.execFileSync(mysqlBin, ['-h', host, '-P', String(port), '-u', 'root', '-N', '-B', '-e', sql, ...(db ? [db] : [])], {
    encoding: 'utf8',
  }).trim();

const identity = query('SELECT VERSION(), @@port, @@datadir').split('\t');
const [version, actualPort, datadir] = identity;
assertSafeIsolatedTarget(host, Number(actualPort), schema, datadir, version);
console.log(`VERIFIED_ISOLATED_TARGET: mysql=${version} host=${host} port=${actualPort} datadir=${datadir} schema=${schema}`);

const tableCount = Number(
  query(`SELECT COUNT(*) FROM information_schema.tables WHERE table_schema='${schema}' AND table_type='BASE TABLE'`)
);
if (tableCount !== 98) {
  throw new Error(`Expected 98 base tables in ${schema}, found ${tableCount}. Run SharedDatasetStage4PreparationTest to initialize/seed ${schema}.`);
}
const flywayMax = query('SELECT COUNT(*), MAX(CAST(version AS UNSIGNED)) FROM flyway_schema_history WHERE success=1', schema);
console.log(`SCHEMA_STATUS: base_tables=${tableCount} flyway=${flywayMax}`);
const colleges = query("SELECT COUNT(*) FROM colleges WHERE code IN ('SYN-AFF-01','SYN-AUT-01')", schema);
const students = query("SELECT COUNT(*) FROM students WHERE student_code LIKE 'STU-UAT-%'", schema);
console.log(`UAT_FIXTURES: synthetic_colleges=${colleges} synthetic_students=${students}`);
