package shopping

import "strings"

// AssignAisle returns conf with name filed under aisle: any existing line for
// the name is removed first, and the aisle section is created if it is new.
func AssignAisle(conf, name, aisle string) string {
	key := strings.ToLower(strings.TrimSpace(name))
	target := strings.TrimSpace(aisle)
	if key == "" || target == "" {
		return conf
	}

	var out []string
	for _, line := range strings.Split(conf, "\n") {
		t := strings.TrimSpace(line)
		isHeader := strings.HasPrefix(t, "[") && strings.HasSuffix(t, "]")
		if !isHeader && !strings.HasPrefix(t, "#") && strings.ToLower(t) == key {
			continue
		}
		out = append(out, line)
	}

	section := -1
	for i, line := range out {
		t := strings.TrimSpace(line)
		if strings.HasPrefix(t, "[") && strings.HasSuffix(t, "]") &&
			strings.EqualFold(strings.TrimSpace(t[1:len(t)-1]), target) {
			section = i
			break
		}
	}

	if section < 0 {
		for len(out) > 0 && strings.TrimSpace(out[len(out)-1]) == "" {
			out = out[:len(out)-1]
		}
		if len(out) > 0 {
			out = append(out, "")
		}
		out = append(out, "["+target+"]", key, "")
		return strings.Join(out, "\n")
	}

	end := section + 1
	for end < len(out) {
		t := strings.TrimSpace(out[end])
		if strings.HasPrefix(t, "[") && strings.HasSuffix(t, "]") {
			break
		}
		end++
	}
	for end > section+1 && strings.TrimSpace(out[end-1]) == "" {
		end--
	}
	out = append(out[:end], append([]string{key}, out[end:]...)...)
	return strings.Join(out, "\n")
}
