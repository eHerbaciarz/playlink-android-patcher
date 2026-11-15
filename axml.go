package main

// Minimal reader for Android binary XML (AndroidManifest.xml inside an APK).
// Only what the patcher needs: package name, minSdk/targetSdk.

import (
	"encoding/binary"
	"errors"
	"unicode/utf16"
)

const (
	attrMinSdk    = 0x0101020c
	attrTargetSdk = 0x01010270
)

type manifestInfo struct {
	Package   string
	MinSdk    int
	TargetSdk int
}

func parseManifest(b []byte) (*manifestInfo, error) {
	if len(b) < 8 || binary.LittleEndian.Uint16(b) != 0x0003 {
		return nil, errors.New("not a binary XML file")
	}
	le := binary.LittleEndian
	var strs []string
	var resIDs []uint32
	info := &manifestInfo{MinSdk: -1, TargetSdk: -1}
	off := int(le.Uint16(b[2:]))
	for off+8 <= len(b) {
		typ := le.Uint16(b[off:])
		hsz := int(le.Uint16(b[off+2:]))
		csz := int(le.Uint32(b[off+4:]))
		if csz < 8 || off+csz > len(b) {
			break
		}
		chunk := b[off : off+csz]
		switch typ {
		case 0x0001: // string pool
			strs = parseStringPool(chunk)
		case 0x0180: // resource map
			for i := hsz; i+4 <= csz; i += 4 {
				resIDs = append(resIDs, le.Uint32(chunk[i:]))
			}
		case 0x0102: // start element
			if hsz+20 > csz {
				break
			}
			ext := chunk[hsz:]
			name := strAt(strs, le.Uint32(ext[4:]))
			attrStart := int(le.Uint16(ext[8:]))
			attrSize := int(le.Uint16(ext[10:]))
			attrCount := int(le.Uint16(ext[12:]))
			for i := 0; i < attrCount; i++ {
				a := ext[attrStart+i*attrSize:]
				if len(a) < 20 {
					break
				}
				nameIdx := le.Uint32(a[4:])
				raw := le.Uint32(a[8:])
				dtype := a[15]
				data := le.Uint32(a[16:])
				var rid uint32
				if int(nameIdx) < len(resIDs) {
					rid = resIDs[nameIdx]
				}
				aname := strAt(strs, nameIdx)
				switch {
				case name == "manifest" && aname == "package":
					info.Package = strAt(strs, raw)
				case name == "uses-sdk" && (rid == attrMinSdk || aname == "minSdkVersion"):
					info.MinSdk = intAttr(dtype, data, strAt(strs, raw))
				case name == "uses-sdk" && (rid == attrTargetSdk || aname == "targetSdkVersion"):
					info.TargetSdk = intAttr(dtype, data, strAt(strs, raw))
				}
			}
		}
		off += csz
	}
	if info.TargetSdk < 0 {
		info.TargetSdk = info.MinSdk
	}
	if info.Package == "" {
		return info, errors.New("package name not found")
	}
	return info, nil
}

func intAttr(dtype byte, data uint32, raw string) int {
	if dtype >= 0x10 && dtype <= 0x1f {
		return int(int32(data))
	}
	n := 0
	for _, c := range raw {
		if c < '0' || c > '9' {
			return -1
		}
		n = n*10 + int(c-'0')
	}
	return n
}

func strAt(s []string, i uint32) string {
	if int(i) < len(s) {
		return s[i]
	}
	return ""
}

func parseStringPool(c []byte) []string {
	le := binary.LittleEndian
	if len(c) < 28 {
		return nil
	}
	count := int(le.Uint32(c[8:]))
	flags := le.Uint32(c[16:])
	strStart := int(le.Uint32(c[20:]))
	utf8 := flags&0x100 != 0
	hsz := int(le.Uint16(c[2:]))
	out := make([]string, 0, count)
	for i := 0; i < count; i++ {
		p := hsz + i*4
		if p+4 > len(c) {
			break
		}
		o := strStart + int(le.Uint32(c[p:]))
		if o >= len(c) {
			out = append(out, "")
			continue
		}
		if utf8 {
			lenPrefix8(c, &o) // UTF-16 length, unused
			n := lenPrefix8(c, &o)
			if o+n > len(c) {
				n = len(c) - o
			}
			out = append(out, string(c[o:o+n]))
		} else {
			n := int(le.Uint16(c[o:]))
			o += 2
			if n&0x8000 != 0 {
				n = (n&0x7fff)<<16 | int(le.Uint16(c[o:]))
				o += 2
			}
			u := make([]uint16, 0, n)
			for j := 0; j < n && o+2*j+1 < len(c); j++ {
				u = append(u, le.Uint16(c[o+2*j:]))
			}
			out = append(out, string(utf16.Decode(u)))
		}
	}
	return out
}

// lenPrefix8 reads a UTF-8 string pool length (1 or 2 bytes) and advances *o.
func lenPrefix8(c []byte, o *int) int {
	n := int(c[*o])
	*o++
	if n&0x80 != 0 {
		n = (n&0x7f)<<8 | int(c[*o])
		*o++
	}
	return n
}
