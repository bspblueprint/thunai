UA="Mozilla/5.0 (Linux; Android) Thunai/1.0 (+https://github.com/bspblueprint/thunai)"
i=0
for s in ICICIBANK HDFCBANK SBIN INFY TCS HCLTECH HINDUNILVR ITC NESTLEIND SUNPHARMA CIPLA DRREDDY BAJAJ-AUTO HEROMOTOCO MARUTI HINDALCO HINDZINC COALINDIA BHARTIARTL INDUSTOWER BEL HAL POWERGRID NTPC ONGC AXISBANK CUB TECHM LTIM DABUR MARICO DIVISLAB TORNTPHARM EICHERMOT TVSMOTOR; do
  i=$((i+1)); curl -s -A "$UA" -D h -o b -w "$i $s %{http_code} %{size_download} %{time_total}\n" https://www.screener.in/company/$s/consolidated/; grep -i "retry-after\|ratelimit" h; [ -n "$1" ] && sleep $1
done
