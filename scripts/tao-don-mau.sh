#!/usr/bin/env bash
# Tạo đơn hàng mẫu qua API công khai, đúng đường khách đặt: thêm vào giỏ → thanh toán → đặt hàng.
# Chỉ dành cho máy local. Cần jq, uuidgen và ít nhất một sản phẩm đang bán, còn hàng (tạo trong CMS).
#
#   scripts/tao-don-mau.sh                    một đơn COD
#   scripts/tao-don-mau.sh BANK_TRANSFER      một đơn chuyển khoản (cần ORDER_BANK_* trong .env)
#   scripts/tao-don-mau.sh COD 5              năm đơn COD (tối đa 50)
#   API=http://localhost:8081/api scripts/tao-don-mau.sh
set -euo pipefail

API="${API:-http://localhost:8080/api}"
METHOD="${1:-COD}"
COUNT="${2:-1}"

die() { echo "Lỗi: $*" >&2; exit 1; }

[[ "$API" =~ ^http://(localhost|127\.0\.0\.1)(:[0-9]+)?/ ]] || die "chỉ chạy với backend trên máy này, không phải $API"
[[ "$METHOD" == COD || "$METHOD" == BANK_TRANSFER ]] || die "cách thanh toán phải là COD hoặc BANK_TRANSFER"
[[ "$COUNT" =~ ^[1-9][0-9]?$ ]] && ((COUNT <= 50)) || die "số đơn phải từ 1 đến 50"
for tool in curl jq uuidgen; do command -v "$tool" >/dev/null || die "cần cài $tool"; done

HEADERS="$(mktemp)"
trap 'rm -f "$HEADERS"' EXIT

# request <GET|POST> <đường dẫn> [body] [mã giỏ] → in body; lỗi HTTP thì dừng và in mã lỗi của API.
request() {
  local args=(-sS -m 10 -X "$1" -D "$HEADERS" -w $'\n%{http_code}' -H 'Content-Type: application/json')
  [[ -n "${3:-}" ]] && args+=(-d "$3")
  [[ -n "${4:-}" ]] && args+=(-H "X-Cart-Token: $4")
  local out status body
  out="$(curl "${args[@]}" "$API$2")" || die "không gọi được $API, backend đã chạy chưa?"
  status="${out##*$'\n'}"
  body="${out%$'\n'*}"
  [[ "$status" == 2* ]] || die "$1 $2 → $status $(jq -r '"\(.code // "") \(.detail // "")"' <<<"$body" 2>/dev/null)"
  printf '%s' "$body"
}

for ((n = 1; n <= COUNT; n++)); do
  # Tìm lại cho từng đơn: đơn trước có thể vừa lấy hết hàng. Thử thêm vào giỏ, món nào được thì dùng.
  token=""
  categories="$(request GET /categories)"
  for category in $(jq -r '.[] | .slug, .children[].slug' <<<"$categories"); do
    products="$(request GET "/categories/$category/products?size=100")"
    for product in $(jq -r '.items[].slug' <<<"$products"); do
      item="$(jq -n --arg slug "$product" --arg key "$(uuidgen)" '{productSlug: $slug, quantity: 1, idempotencyKey: $key}')"
      if (request POST /cart/items "$item") >/dev/null 2>&1; then
        token="$(awk 'tolower($1) == "x-cart-token:" {print $2}' "$HEADERS" | tr -d '\r')"
        break 2
      fi
    done
  done
  [[ -n "$token" ]] || die "không có sản phẩm nào đang bán và còn hàng. Tạo một sản phẩm trong CMS rồi chạy lại"

  checkout="$(request GET /checkout "" "$token")"
  jq -e --arg method "$METHOD" '.paymentMethods | index($method)' <<<"$checkout" >/dev/null ||
    die "backend chưa bật $METHOD (chuyển khoản cần ORDER_BANK_* trong .env)"

  # Số ngẫu nhiên: mỗi số điện thoại chỉ được có 3 đơn chờ xác nhận.
  phone="$(printf '09%04d%04d' $((RANDOM % 10000)) $((RANDOM % 10000)))"
  body="$(jq -n --arg quote "$(jq -r .quoteId <<<"$checkout")" --arg key "$(uuidgen)" --arg method "$METHOD" \
    --arg phone "$phone" --arg name "Khách Mẫu $n" '{
      quoteId: $quote, idempotencyKey: $key, paymentMethod: $method, recipientName: $name, phone: $phone,
      addressLine: "12 Lê Lợi", ward: "Phường Bến Thành", province: "TP. Hồ Chí Minh", note: "Đơn mẫu"}')"
  order="$(request POST /orders "$body" "$token")"
  jq -r '"\(.code)  \(.paymentMethod)  \(.grandTotal)đ  \(.phone)"' <<<"$order"
done
