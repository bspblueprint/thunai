# ask.sh questions.tsv answers.jsonl [part/of]
cd "$(dirname "$0")"; ASK=$1 OUT=$2 PART=$3 java ${FAKE} -Duser.timezone=Asia/Kolkata -Drobolectric.logging=/tmp/robo.log -XX:+UseSerialGC -cp "$(cat cp.txt)" org.junit.runner.JUnitCore com.bspblueprint.aihelper.Talk > ${2%.jsonl}.log 2>&1; grep -E "^OK|Failures|^[0-9]+\)" -A6 ${2%.jsonl}.log | head -20
