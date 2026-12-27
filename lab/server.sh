# llama.cpp's server with the model files of the app, kept by the cache of the workflow
mkdir -p ~/m; cd ~/m; H=https://huggingface.co
[ -f g.gguf ] || curl -fsSL --retry 3 -o g.gguf $H/unsloth/gemma-4-E2B-it-qat-GGUF/resolve/main/gemma-4-E2B-it-qat-UD-Q4_K_XL.gguf &
[ -f l.gguf ] || curl -fsSL --retry 3 -o l.gguf $H/LiquidAI/LFM2.5-350M-GGUF/resolve/main/LFM2.5-350M-Q4_K_M.gguf &
if [ ! -x llama-server ]; then
  git clone -q --depth 1 -b b13663 https://github.com/ggml-org/llama.cpp s 2> /dev/null
  cmake -S s -B b -DCMAKE_BUILD_TYPE=Release -DBUILD_SHARED_LIBS=OFF -DLLAMA_CURL=OFF -DLLAMA_BUILD_TESTS=OFF -DLLAMA_BUILD_EXAMPLES=OFF > /dev/null 2>&1
  cmake --build b -j4 --target llama-server 2>&1 | tail -1; cp b/bin/llama-server .; rm -rf s b
fi
wait
./llama-server -m g.gguf -c 4096 -np 1 -t 4 --port 8099 --no-webui > g.log 2>&1 &
./llama-server -m l.gguf -c 2048 -np 1 -t 4 --port 8098 --no-webui > l.log 2>&1 &
for i in $(seq 90); do curl -sf http://127.0.0.1:8099/health > /dev/null && curl -sf http://127.0.0.1:8098/health > /dev/null && exit 0; sleep 1; done; tail -20 g.log; exit 1
