# Instruções e artefatos para deploy do serviço de CEP, que consulta a collection `cep` do MongoDB.

useradd -r -m -s /sbin/nologin ceps
chown -R ceps:ceps /opt/ceps

cat /etc/systemd/system/ceps.service
```
[Unit]
Description=ceps
After=syslog.target network.target

[Service]
User=ceps
Group=ceps
WorkingDirectory=/opt/ceps
EnvironmentFile=/opt/ceps/.env
ExecStart=/usr/bin/java -Xms256m -Xmx1g -jar /opt/ceps/ceps.jar --spring.profiles.active=prod
SuccessExitStatus=143
Restart=always
RestartSec=10

# Endurecimento de Segurança no Systemd
ProtectSystem=full
ProtectHome=true
PrivateTmp=true
NoNewPrivileges=true

[Install]
WantedBy=multi-user.target
```

cat /usr/local/bin/deploy-ceps.sh
```bash
#!/bin/bash
# Instala uma nova versao do ceps. Executado via "mvn deploy" (ssh + sudo).
# Instalar no servidor:  sudo install -o root -g root -m 755 deploy-ceps.sh /usr/local/bin/deploy-ceps.sh
set -euo pipefail

SRC="${1:-/home/distsysdeploy/ceps.jar}"
DEST_DIR=/opt/ceps
JAR_NAME=ceps.jar
SERVICE=ceps
WAIT_SECONDS=120

# Aceita apenas o jar enviado pelo usuario de deploy
case "$(readlink -f "$SRC")" in
  /home/distsysdeploy/ceps.jar) ;;
  *) echo "Caminho do jar nao permitido: $SRC" >&2; exit 2 ;;
esac
[ -s "$SRC" ] || { echo "Jar nao encontrado ou vazio: $SRC" >&2; exit 2; }
[ "$(head -c 2 "$SRC")" = "PK" ] || { echo "Arquivo nao e um jar valido: $SRC" >&2; exit 2; }

echo ">> Parando $SERVICE"
systemctl stop "$SERVICE"

# Mantem a versao anterior para rollback rapido: cp /opt/ceps/ceps.jar.prev /opt/ceps/ceps.jar
[ -f "$DEST_DIR/$JAR_NAME" ] && cp -f "$DEST_DIR/$JAR_NAME" "$DEST_DIR/$JAR_NAME.prev"

echo ">> Instalando $SRC em $DEST_DIR"
cp --force "$SRC" "$DEST_DIR/$JAR_NAME"

chown -Rf ceps: "$DEST_DIR"

SINCE="$(date '+%Y-%m-%d %H:%M:%S')"
echo ">> Iniciando $SERVICE"
systemctl start "$SERVICE"

echo ">> Aguardando a aplicacao subir (ate ${WAIT_SECONDS}s)..."
for ((i = 0; i < WAIT_SECONDS; i += 2)); do
  if journalctl -u "$SERVICE" --since "$SINCE" --no-pager -q | grep -qE "Started [A-Za-z0-9_]+ in [0-9]+(\.[0-9]+)? seconds"; then
    journalctl -u "$SERVICE" --since "$SINCE" --no-pager -q | tail -n 25
    echo ">> OK: $SERVICE iniciado."
    exit 0
  fi
  if ! systemctl is-active --quiet "$SERVICE" && journalctl -u "$SERVICE" --since "$SINCE" --no-pager -q | grep -q "APPLICATION FAILED TO START\|Exception"; then
    break
  fi
  sleep 2
done

echo ">> FALHA: $SERVICE nao confirmou a inicializacao. Ultimas linhas do log:" >&2
journalctl -u "$SERVICE" --since "$SINCE" --no-pager -q | tail -n 60 >&2
echo ">> Para voltar a versao anterior: sudo systemctl stop $SERVICE && sudo cp $DEST_DIR/$JAR_NAME.prev $DEST_DIR/$JAR_NAME && sudo systemctl start $SERVICE" >&2
exit 1
```

visudo -f /etc/sudoers.d/distsysdeploy
```
distsysdeploy ALL=(root) NOPASSWD: /usr/local/bin/deploy-ceps.sh /home/distsysdeploy/ceps.jar
```

systemctl daemon-reload
systemctl enable ceps
systemctl start ceps
journalctl -u ceps -f -n 200
