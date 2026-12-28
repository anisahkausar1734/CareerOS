// Internal reviewed entry point for opportunity analysis; no listing data in the URL.
export const INTERNSHIP_ANALYZE_PATH="/internships?mode=analyze";
export const opportunityMode=params=>params.get("mode")==="analyze"?"manual":"explore";
