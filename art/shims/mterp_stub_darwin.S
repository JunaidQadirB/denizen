// mterp (the arm64 assembly interpreter) is not ported to Mach-O yet; the
// macOS build runs the C++ switch interpreter (ART_USE_CXX_INTERPRETER=1).
// These symbols satisfy references from mterp.cc / thread.cc. The handler
// table keeps its real size (256 opcodes x 128 bytes) so CheckMterpAsmConstants
// stays consistent, and ExecuteMterpImpl traps if anything ever reaches it.
    .text
    .p2align 7
    .globl _artMterpAsmInstructionStart
    .private_extern _artMterpAsmInstructionStart
_artMterpAsmInstructionStart:
    .rept 256 * 128 / 4
    brk #0
    .endr
    .globl _artMterpAsmInstructionEnd
    .private_extern _artMterpAsmInstructionEnd
_artMterpAsmInstructionEnd:
    .globl _ExecuteMterpImpl
    .private_extern _ExecuteMterpImpl
    .p2align 2
_ExecuteMterpImpl:
    brk #0
