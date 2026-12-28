// Conservative signals for explicit non-requirement and preference wording.
// "No active backlogs" and numeric maximum restrictions are not negations
// of the requirement itself and must remain comparable eligibility conditions.
export const negatedRequirement=/\b(?:not\s+(?:required|mandatory|necessary|needed|essential|a must)|no\s+(?:requirement|need)\s+(?:for|to)|no\s+(?!(?:more|less)\s+than\b|(?:active|pending)\s+backlogs?\b)[^\n.!?;:]{1,80}?\s+(?:is\s+|are\s+)?(?:required|mandatory|necessary|needed|essential)|(?:does|do)\s+not\s+require)\b/i;
export const preferenceWording=/\b(?:preferred|desirable|nice to have|optional|(?:is|are|would be)\s+(?:a\s+)?(?:plus|bonus|advantage))\b/i;
