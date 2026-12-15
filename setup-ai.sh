#!/usr/bin/env bash
#
# Sets up the AI features of Flowable Work and Design for the training: asks for your training project
# (from the training preparation email) and the API key you receive during the training, writes them to
# ~/.flowable/ai-training.properties and checks that the key works. Restart Work and Design afterwards.
# Windows version: setup-ai.cmd

set -u

CONFIG_DIR="$HOME/.flowable"
CONFIG_FILE="$CONFIG_DIR/ai-training.properties"

echo "Flowable AI setup"
echo "================="
echo

read -r -p "Training project from the email (e.g. tra-0090): " PROJECT
PROJECT=$(printf '%s' "$PROJECT" | tr -d '[:space:]' | tr '[:upper:]' '[:lower:]')
if [ -z "$PROJECT" ]; then
    echo "No training project given, nothing changed."
    exit 1
fi

read -r -p "API key (you receive it during the training): " API_KEY
API_KEY=$(printf '%s' "$API_KEY" | tr -d '[:space:]')
if [ -z "$API_KEY" ]; then
    echo "No API key given, nothing changed."
    exit 1
fi

BASE_URL="https://$PROJECT-training-resource.services.ai.azure.com/openai"

mkdir -p "$CONFIG_DIR"
# The file holds the API key: readable only by you
(umask 077 && cat > "$CONFIG_FILE") <<EOF
# Written by setup-ai.sh: the Azure OpenAI resource of your training project, read by Flowable Work and Design
spring.ai.openai.base-url=$BASE_URL
spring.ai.openai.api-key=$API_KEY
EOF
chmod 600 "$CONFIG_FILE"
echo
echo "Saved to $CONFIG_FILE"

if ! command -v curl >/dev/null 2>&1; then
    echo "curl is not installed: could not check the key. Restart Flowable Work and Design and try an AI feature."
    exit 0
fi

echo "Checking the connection..."
STATUS=$(curl -s -o /dev/null -w '%{http_code}' --max-time 15 -H "Authorization: Bearer $API_KEY" "$BASE_URL/v1/models")
case "$STATUS" in
    200) echo "OK: the key works. Restart Flowable Work and Design to use it." ;;
    401|403) echo "The key was rejected (HTTP $STATUS). Check the key and run this script again." ;;
    000) echo "Could not reach $BASE_URL. Check the training project name and your network (proxy, VPN)." ;;
    *) echo "Unexpected answer (HTTP $STATUS) from $BASE_URL. Check the training project name, or ask your trainer." ;;
esac
