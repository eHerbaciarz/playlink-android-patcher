package main

// Fills empty translations in a Unity I2 Localization "LanguageSource" object.
// The object is the last one in its serialized file, so it can be resized in
// place: only the object-table size field and the header file size change.

import (
	"bytes"
	"crypto/sha256"
	"encoding/binary"
	"encoding/hex"
	"encoding/json"
	"fmt"
)

type translationPack struct {
	Description     string            `json:"description"`
	Package         string            `json:"package"`
	Asset           string            `json:"asset"`
	SHA256          string            `json:"sha256"`
	ObjectOffset    int               `json:"object_offset"`
	ObjectSize      int               `json:"object_size"`
	SizeFieldOffset int               `json:"size_field_offset"`
	Languages       int               `json:"languages"`
	LanguageIndex   int               `json:"language_index"`
	Terms           map[string]string `json:"terms"`
}

func loadTranslationPack(b []byte) (*translationPack, error) {
	var t translationPack
	if err := json.Unmarshal(b, &t); err != nil {
		return nil, err
	}
	return &t, nil
}

func (t *translationPack) matches(asset []byte) bool {
	h := sha256.Sum256(asset)
	return hex.EncodeToString(h[:]) == t.SHA256
}

func (t *translationPack) apply(asset []byte) ([]byte, error) {
	if !t.matches(asset) {
		return nil, fmt.Errorf("asset checksum mismatch")
	}
	le := binary.LittleEndian
	obj := append([]byte(nil), asset[t.ObjectOffset:t.ObjectOffset+t.ObjectSize]...)
	if t.ObjectOffset+t.ObjectSize != len(asset) {
		return nil, fmt.Errorf("object is not the last one in the file")
	}
	readStr := func(o int) (string, int) {
		n := int(le.Uint32(obj[o:]))
		s := string(obj[o+4 : o+4+n])
		end := o + 4 + n
		end += (4 - end%4) % 4
		return s, end
	}
	enc := func(s string) []byte {
		b := make([]byte, 4, 8+len(s))
		le.PutUint32(b, uint32(len(s)))
		b = append(b, s...)
		for len(b)%4 != 0 {
			b = append(b, 0)
		}
		return b
	}
	for key, val := range t.Terms {
		k := enc(key)
		i := bytes.Index(obj, k)
		if i < 0 {
			return nil, fmt.Errorf("term %s not found", key)
		}
		_, o := readStr(i)
		o += 4            // TermType
		_, o = readStr(o) // Description
		if int(le.Uint32(obj[o:])) != t.Languages {
			return nil, fmt.Errorf("term %s: unexpected language count", key)
		}
		o += 4
		for li := 0; li < t.LanguageIndex; li++ {
			_, o = readStr(o)
		}
		cur, end := readStr(o)
		if cur != "" {
			continue // already translated, keep it
		}
		obj = append(obj[:o], append(enc(val), obj[end:]...)...)
	}
	out := append(append([]byte(nil), asset[:t.ObjectOffset]...), obj...)
	le.PutUint32(out[t.SizeFieldOffset:], uint32(len(obj)))
	binary.BigEndian.PutUint32(out[4:], uint32(len(out)))
	return out, nil
}
