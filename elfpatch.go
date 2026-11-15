package main

// Redirects the allocator imports of an arm64 Unity libunity.so to libmkal.so.
//
// Unity 2017.x/2018.x UnityDefaultAllocator tracks every malloc'd block in a table
// that only supports addresses from 5 distinct 4 GB windows ("Using memoryadresses
// from more that 16GB of memory"). Scudo on Android 11+ spreads allocations wider,
// so the game crashes. libmkal.so serves those allocations from one contiguous arena.
//
// The patch renames the imported symbols in .dynstr (same length or shorter),
// clears their symbol version, and repoints DT_NEEDED "libstdc++.so" to "libmkal.so"
// (libmkal.so itself depends on libstdc++.so, so nothing is lost).

import (
	"bytes"
	"debug/elf"
	"encoding/binary"
	"errors"
	"fmt"
)

var allocRenames = [][2]string{
	{"malloc", "mk_mal"},
	{"free", "mkfr"},
	{"calloc", "mk_cal"},
	{"realloc", "mk_real"},
	{"memalign", "mk_memal"},
}

const neededFrom, neededTo = "libstdc++.so", "libmkal.so"

// unityAllocBugPresent reports whether libunity contains the 5-slot address table.
func unityAllocBugPresent(lib []byte) bool {
	return bytes.Contains(lib, []byte("Using memoryadresses from more that 16GB of memory"))
}

func patchLibUnity(lib []byte) ([]byte, error) {
	f, err := elf.NewFile(bytes.NewReader(lib))
	if err != nil {
		return nil, err
	}
	if f.Class != elf.ELFCLASS64 || f.Machine != elf.EM_AARCH64 {
		return nil, errors.New("not an arm64 ELF")
	}
	out := append([]byte(nil), lib...)
	le := binary.LittleEndian
	dynsym := f.Section(".dynsym")
	dynstr := f.Section(".dynstr")
	versym := f.Section(".gnu.version")
	dynamic := f.Section(".dynamic")
	if dynsym == nil || dynstr == nil || dynamic == nil {
		return nil, errors.New("missing dynamic sections")
	}
	strOff := int(dynstr.Offset)
	strEnd := strOff + int(dynstr.Size)
	cstr := func(o uint32) string {
		s := strOff + int(o)
		e := bytes.IndexByte(out[s:strEnd], 0)
		return string(out[s : s+e])
	}

	// Collect every string offset referenced anywhere, so we never corrupt a
	// string that shares bytes (suffix merging) with the one we rename.
	refs := map[uint32]bool{}
	nsym := int(dynsym.Size / 24)
	for i := 0; i < nsym; i++ {
		refs[le.Uint32(out[int(dynsym.Offset)+i*24:])] = true
	}
	for o := int(dynamic.Offset); o+16 <= int(dynamic.Offset+dynamic.Size); o += 16 {
		tag := elf.DynTag(le.Uint64(out[o:]))
		if tag == elf.DT_NEEDED || tag == elf.DT_SONAME {
			refs[uint32(le.Uint64(out[o+8:]))] = true
		}
		if tag == elf.DT_NULL {
			break
		}
	}
	if s := f.Section(".gnu.version_r"); s != nil {
		o := int(s.Offset)
		for {
			cnt := int(le.Uint16(out[o+2:]))
			refs[le.Uint32(out[o+4:])] = true
			a := o + int(le.Uint32(out[o+8:]))
			for j := 0; j < cnt; j++ {
				refs[le.Uint32(out[a+8:])] = true
				a += int(le.Uint32(out[a+12:]))
			}
			next := le.Uint32(out[o+12:])
			if next == 0 {
				break
			}
			o += int(next)
		}
	}
	if s := f.Section(".gnu.version_d"); s != nil {
		o := int(s.Offset)
		for {
			cnt := int(le.Uint16(out[o+6:]))
			a := o + int(le.Uint32(out[o+12:]))
			for j := 0; j < cnt; j++ {
				refs[le.Uint32(out[a:])] = true
				a += int(le.Uint32(out[a+4:]))
			}
			next := le.Uint32(out[o+16:])
			if next == 0 {
				break
			}
			o += int(next)
		}
	}

	rename := func(from, to string) error {
		if len(to) > len(from) {
			return fmt.Errorf("replacement %q longer than %q", to, from)
		}
		needle := append(append([]byte{0}, from...), 0)
		i := bytes.Index(out[strOff:strEnd], needle)
		if i < 0 {
			return fmt.Errorf("string %q not found", from)
		}
		so := uint32(i + 1)
		for r := range refs {
			if r > so && r <= so+uint32(len(from)) {
				return fmt.Errorf("string %q is shared with another symbol", from)
			}
		}
		p := strOff + int(so)
		copy(out[p:], to)
		for k := len(to); k < len(from); k++ {
			out[p+k] = 0
		}
		return nil
	}

	// Symbols: find the undefined imports and clear their version requirement.
	found := 0
	for i := 1; i < nsym; i++ {
		so := int(dynsym.Offset) + i*24
		name := cstr(le.Uint32(out[so:]))
		shndx := le.Uint16(out[so+6:])
		for _, r := range allocRenames {
			if name == r[0] && shndx == 0 {
				if versym != nil {
					le.PutUint16(out[int(versym.Offset)+2*i:], 1)
				}
				found++
			}
		}
	}
	if found != len(allocRenames) {
		return nil, fmt.Errorf("expected %d allocator imports, found %d", len(allocRenames), found)
	}
	for _, r := range allocRenames {
		if err := rename(r[0], r[1]); err != nil {
			return nil, err
		}
	}
	if err := rename(neededFrom, neededTo); err != nil {
		return nil, err
	}
	return out, nil
}

// libUnityPatchable checks the preconditions without modifying anything.
func libUnityPatchable(lib []byte) error {
	_, err := patchLibUnity(lib)
	return err
}
