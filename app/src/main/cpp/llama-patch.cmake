# Changes to the fixed version of llama.cpp, made once after it is unpacked. Each must fit exactly: another version of llama.cpp stops the build here.
# They keep the list of the words' numbers (token_embd, 226 MB in Gemma 4) in the file, as llama.cpp already does with the bigger list for each
# layer: a word needs one row of it. The packed copy of it that writes the answer is still read whole, but not through the memory map.
function(change file from to)
    file(READ "${file}" text)
    string(FIND "${text}" "${to}" done)
    if(NOT done EQUAL -1)
        return()
    endif()
    string(FIND "${text}" "${from}" at)
    if(at EQUAL -1)
        message(FATAL_ERROR "llama-patch.cmake doesn't fit ${file} any more")
    endif()
    string(REPLACE "${from}" "${to}" text "${text}")
    file(WRITE "${file}" "${text}")
endfunction()

change(src/models/gemma4.cpp
    "tok_embd = create_tensor(tn(LLM_TENSOR_TOKEN_EMBD, \"weight\"), {n_embd, n_vocab}, 0)"
    "tok_embd = create_tensor(tn(LLM_TENSOR_TOKEN_EMBD, \"weight\"), {n_embd, n_vocab}, TENSOR_READ_LAZY)")
change(src/llama-model-loader.cpp
    "const bool from_mapping = use_mmap || lazy.has(cur)"
    "const bool from_mapping = use_mmap || (lazy.has(cur) && !cur->data)")
