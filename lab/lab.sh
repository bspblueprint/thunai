set -e
s=$1; shift
if [ $s = hear ]; then
  python3 -m venv v; v/bin/pip install -q sherpa-onnx==2.0.4 numpy &
  R=https://github.com/k2-fsa/sherpa-onnx/releases/download
  curl -fsSL --retry 3 $R/tts-models/kokoro-multi-lang-v1_0.tar.bz2 | tar xj &
  mkdir p; curl -fsSL --retry 3 $R/asr-models/sherpa-onnx-nemo-parakeet_tdt_transducer_110m-en-36000-int8.tar.bz2 | tar xj -C p --strip-components=2; ls p; wait
  v/bin/python lab/hear.py "$@"; exit
fi
if [ "$1" = lite ]; then
  curl -fsSL --retry 3 -o m.litertlm https://huggingface.co/litert-community/gemma-4-E2B-it-litert-lm/resolve/main/gemma-4-E2B-it.litertlm &
  python3 -m venv v; v/bin/pip install -q litert-lm-api==0.21.0; wait
  v/bin/python lab/$s.py "$@" 2> e.log || { tail -30 e.log; exit 1; }
  exit 0
fi
if [ "$1" = lfm ]; then u=LiquidAI/LFM2.5-350M-GGUF/resolve/main/LFM2.5-350M-Q4_K_M.gguf; else u=unsloth/gemma-4-E2B-it-qat-GGUF/resolve/main/gemma-4-E2B-it-qat-UD-Q4_K_XL.gguf; fi
curl -fsSL --retry 3 -o m.gguf https://huggingface.co/$u &
git clone -q --depth 1 -b b13663 https://github.com/ggml-org/llama.cpp l 2> /dev/null
cmake -S l -B b -DCMAKE_BUILD_TYPE=Release -DLLAMA_CURL=OFF -DLLAMA_BUILD_TESTS=OFF -DLLAMA_BUILD_EXAMPLES=OFF > /dev/null 2>&1
cmake --build b -j4 --target llama-server 2>&1 | tail -1
wait
b/bin/llama-server -m m.gguf -c 4096 -np 1 -t 4 --port 8099 --no-webui > s.log 2>&1 &
for i in $(seq 90); do curl -sf http://127.0.0.1:8099/health > /dev/null && break; sleep 2; done
python3 lab/$s.py "$@" || { tail -30 s.log; exit 1; }
