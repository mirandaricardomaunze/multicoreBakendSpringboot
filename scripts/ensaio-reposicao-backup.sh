#!/bin/bash
# Ensaio de reposição: prova que o backup mais recente se consegue repor.
#   1. decifra o .dump.enc mais recente de data/backups (contentor Java temporário, sem rede);
#   2. repõe-o numa base PostgreSQL temporária, sem rede, separada da produção;
#   3. compara o número de linhas de cada tabela com a base real (que só é lida);
#   4. apaga tudo no fim (o ficheiro decifrado é destruído com shred).
# Uso no VPS, na pasta do repositório:  sudo bash scripts/ensaio-reposicao-backup.sh
# Repetir uma vez por mês e depois de mudar a versão do PostgreSQL ou a chave ATTACHMENT_KEY.
set -euo pipefail
REPO=$(cd "$(dirname "$0")/.." && pwd)
cd "$REPO"
KEY=$(grep -E '^ATTACHMENT_KEY=' .env | tail -1 | cut -d= -f2- | tr -d '"'"'"'\r')
DBU=$(grep -E '^DB_USER=' .env | tail -1 | cut -d= -f2- | tr -d '"\r'); DBU=${DBU:-multicore}
DBN=$(grep -E '^DB_NAME=' .env | tail -1 | cut -d= -f2- | tr -d '"\r'); DBN=${DBN:-multicore}
IMG=$(grep -E '^POSTGRES_IMAGE=' .env | tail -1 | cut -d= -f2- | tr -d '"\r'); IMG=${IMG:-postgres:16}
[ -n "$KEY" ] || { echo "ERRO: ATTACHMENT_KEY não está no .env"; exit 1; }
BK=$(ls -t data/backups/*.dump.enc 2>/dev/null | head -1)
[ -n "$BK" ] || { echo "ERRO: não há backups cifrados em data/backups"; exit 1; }
WORK=$(mktemp -d /tmp/ensaio-backup.XXXXXX); chmod 700 "$WORK"
PG=ensaio-reposicao-pg
cleanup() { docker rm -f $PG >/dev/null 2>&1 || true; shred -u "$WORK"/*.dump 2>/dev/null || true; rm -rf "$WORK"; }
trap cleanup EXIT
echo "== 1. Backup escolhido: $BK ($(du -h "$BK" | cut -f1), $(date -r "$BK" '+%Y-%m-%d %H:%M'))"

cat > "$WORK/DecryptBackup.java" <<'JAVA'
import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.io.*;
import java.nio.ByteBuffer;
import java.util.Arrays;
import java.util.Base64;

/** Decifra um backup .dump.enc (formato MCB1 do BackupFileCipher): java DecryptBackup.java <entrada> <saida>; chave em ATTACHMENT_KEY. */
public class DecryptBackup {
    public static void main(String[] a) throws Exception {
        String k = System.getenv("ATTACHMENT_KEY");
        if (k == null || k.isBlank()) throw new IllegalStateException("ATTACHMENT_KEY em falta");
        SecretKeySpec key = new SecretKeySpec(Base64.getDecoder().decode(k.trim()), "AES");
        try (DataInputStream in = new DataInputStream(new BufferedInputStream(new FileInputStream(a[0])));
             OutputStream out = new BufferedOutputStream(new FileOutputStream(a[1]))) {
            if (!Arrays.equals(in.readNBytes(4), new byte[]{'M', 'C', 'B', '1'})) throw new IOException("não é um backup MCB1");
            byte[] nonce = in.readNBytes(8);
            byte[] sealed = chunk(in);
            long blocks = 0;
            for (int i = 0; ; i++) {
                byte[] next = sealed == null ? null : chunk(in);
                Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
                c.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(128, ByteBuffer.allocate(12).put(nonce).putInt(i).array()));
                c.updateAAD(new byte[]{(byte) (next == null ? 1 : 0)});
                out.write(c.doFinal(sealed));
                blocks++;
                if (next == null) break;
                sealed = next;
            }
            System.out.println("decifrado: " + blocks + " bloco(s), todos autenticados");
        }
    }

    private static byte[] chunk(DataInputStream in) throws IOException {
        int n;
        try { n = in.readInt(); } catch (EOFException end) { return null; }
        if (n <= 0 || n > 1024 * 1024 + 16) throw new IOException("bloco inválido");
        byte[] b = in.readNBytes(n);
        if (b.length != n) throw new IOException("ficheiro truncado");
        return b;
    }
}
JAVA
cp "$BK" "$WORK/backup.dump.enc"; chmod 644 "$WORK/backup.dump.enc" "$WORK/DecryptBackup.java"; chmod 777 "$WORK"
echo "== 2. A decifrar (contentor Java temporário, sem rede)"
docker run --rm --network none -m 384m -e ATTACHMENT_KEY="$KEY" -v "$WORK":/w -w /w eclipse-temurin:21-jdk \
  java -Xmx128m DecryptBackup.java backup.dump.enc backup.dump
rm -f "$WORK/backup.dump.enc"; chmod 700 "$WORK"

echo "== 3. A repor numa base temporária ($IMG, sem rede)"
docker run -d --name $PG --network none -m 512m -e POSTGRES_PASSWORD=ensaio -e POSTGRES_USER=ensaio -e POSTGRES_DB=ensaio "$IMG" >/dev/null
for i in $(seq 1 60); do docker exec $PG pg_isready -U ensaio -d ensaio -q 2>/dev/null && break; sleep 1; done
sleep 2
docker cp "$WORK/backup.dump" $PG:/tmp/backup.dump
docker exec $PG pg_restore -U ensaio -d ensaio --no-owner --no-privileges --exit-on-error /tmp/backup.dump
echo "   reposição sem erros"

COUNT_SQL="select table_name || '|' || (xpath('/row/c/text()', query_to_xml(format('select count(*) as c from %I.%I', table_schema, table_name), false, true, '')))[1]::text from information_schema.tables where table_schema='public' and table_type='BASE TABLE' order by 1"
docker exec $PG psql -U ensaio -d ensaio -At -c "$COUNT_SQL" > "$WORK/backup.txt"
docker compose exec -T db psql -U "$DBU" -d "$DBN" -At -c "$COUNT_SQL" > "$WORK/prod.txt"

echo "== 4. Comparação com a base real (linhas por tabela)"
python3 - "$WORK/backup.txt" "$WORK/prod.txt" <<'PY'
import sys
def load(p): return dict(l.strip().split('|',1) for l in open(p) if '|' in l)
b,p=load(sys.argv[1]),load(sys.argv[2])
bt=sum(int(v) for v in b.values()); pt=sum(int(v) for v in p.values())
print(f"   tabelas: backup {len(b)}, produção {len(p)}")
print(f"   linhas:  backup {bt}, produção {pt}")
keys=[k for k in b if any(w in k for w in ('sale','invoice','product','customer','stock','payment','cash','company','app_user','supplier','purchase'))]
print("   principais tabelas (backup / produção):")
for k in sorted(keys, key=lambda k:-int(p.get(k,0)))[:15]: print(f"     {k:40s} {b[k]:>8} / {p.get(k,'-')}")
miss=[k for k in p if k not in b]; extra=[k for k in b if k not in p]
more=[k for k in b if k in p and int(b[k])>int(p[k])]
probs=[]
if miss: probs.append(f"tabelas da produção que faltam no backup: {miss}")
if bt==0: probs.append("o backup não tem dados")
if more: print(f"   nota: {len(more)} tabela(s) tinham mais linhas no backup (normal em sessões e registos temporários apagados depois): {more[:8]}")
print()
if probs:
    print("== RESULTADO: VERIFICAR"); [print("   - "+x) for x in probs]
else:
    print("== RESULTADO: ENSAIO OK - o backup decifra, repõe sem erros e tem os dados (a produção pode ter mais linhas, criadas depois do backup)")
PY
