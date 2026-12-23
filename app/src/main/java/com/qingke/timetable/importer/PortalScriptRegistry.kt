package com.qingke.timetable.importer

/**
 * Preserved Academic Portal WebView extraction scripts.
 * Even when a school currently only distributes schedule photos, users who have
 * standard ZhengFang / QiangZhi / HTML table portals can log in via the in-app WebView
 * and extract structured courses directly into the same review editor.
 */
data class PortalAdapter(
    val id: String,
    val name: String,
    val description: String,
    val extractorJs: String
)

object PortalScriptRegistry {

    val adapters = listOf(
        PortalAdapter(
            id = "generic_table",
            name = "通用网页课表提取（正方 / 强智 / 树维兼容）",
            description = "自动扫描当前网页中的 7 列课表表格，提取课程名、教室与周次",
            extractorJs = GENERIC_TABLE_EXTRACTOR_JS
        )
    )

    /**
     * Best-effort client-side JS extractor that scans standard Chinese university
     * timetable HTML tables and returns JSON matching PhotoTimetableImporter.parseCoursesFromAiText.
     */
    const val GENERIC_TABLE_EXTRACTOR_JS = """
        (function() {
            try {
                var results = [];
                var tables = document.querySelectorAll('table');
                var bestTable = null;
                var bestScore = 0;
                tables.forEach(function(t) {
                    var txt = t.innerText || '';
                    var score = 0;
                    if (txt.indexOf('星期一') >= 0 || txt.indexOf('周一') >= 0) score += 3;
                    if (txt.indexOf('星期二') >= 0 || txt.indexOf('周二') >= 0) score += 2;
                    if (txt.indexOf('星期三') >= 0 || txt.indexOf('周三') >= 0) score += 2;
                    if (t.rows.length >= 5) score += 2;
                    if (score > bestScore) { bestScore = score; bestTable = t; }
                });
                if (!bestTable) return JSON.stringify({ courses: [] });
                for (var r = 1; r < bestTable.rows.length; r++) {
                    var row = bestTable.rows[r];
                    for (var c = 1; c < row.cells.length && c <= 7; c++) {
                        var cellText = (row.cells[c].innerText || '').trim();
                        if (cellText.length < 2) continue;
                        var lines = cellText.split(/\n+/).map(function(s){ return s.trim(); }).filter(Boolean);
                        if (lines.length === 0) continue;
                        var name = lines[0];
                        var weekMatch = cellText.match(/(\d+-\d+周?|\d+,\d+[\d,-]*周?)/);
                        var location = lines.length >= 2 ? lines[1] : '';
                        var teacher = lines.length >= 3 ? lines[2] : '';
                        var startP = Math.min(11, (r - 1) * 2 + 1);
                        var endP = Math.min(12, startP + 1);
                        results.push({
                            name: name,
                            teacher: teacher,
                            location: location,
                            dayOfWeek: c,
                            startPeriod: startP,
                            endPeriod: endP,
                            weeksSpec: weekMatch ? weekMatch[1] : '1-16',
                            credits: 2.0,
                            note: ''
                        });
                    }
                }
                return JSON.stringify({ courses: results });
            } catch (e) {
                return JSON.stringify({ courses: [], error: String(e) });
            }
        })();
    """
}
