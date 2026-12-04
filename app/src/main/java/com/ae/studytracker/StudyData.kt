package com.ae.studytracker

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate

data class StudyWeek(
    val week: Int,
    val phase: Int,
    val subject: String,
    val topics: String,
    val weekendTarget: String,
    val vodDone: Boolean = false,
    val pyqDone: Boolean = false,
    val weekendDone: Boolean = false,
    val hoursLogged: Double = 0.0,
    val movedToBacklog: Boolean = false
) {
    val isCompleted: Boolean
        get() = vodDone && pyqDone && weekendDone
}

data class DailyBlock(
    val id: String,
    val title: String,
    val duration: String,
    val description: String,
    val done: Boolean = false
)

object StudyRepository {
    private const val PREFS_NAME = "ae_study_tracker_prefs"
    private const val KEY_WEEKS = "weeks_json"
    private const val KEY_START_DATE = "start_date"
    private const val KEY_DAILY_DATE = "daily_date"
    private const val KEY_DAILY_BLOCKS = "daily_blocks_json"
    private const val KEY_STREAK = "daily_streak"

    fun defaultWeeks(): List<StudyWeek> = listOf(
        StudyWeek(1, 1, "Network Theory", "KCL/KVL, Network Theorems, Graph Theory", "100 PYQs + Formula Sheet"),
        StudyWeek(2, 1, "Network Theory", "Transients, AC Analysis, Resonance, Two-Port Networks", "Subject Test (Network)"),
        StudyWeek(3, 1, "Electrical Machines", "Magnetic Circuits, Single & Three-Phase Transformers", "100 PYQs (Transformers)"),
        StudyWeek(4, 1, "Electrical Machines", "DC Machines (Generators, Motors, Speed Control)", "Backlog + Revision (Wks 1-4)"),
        StudyWeek(5, 1, "Electrical Machines", "3-Phase Induction Motors, Single-Phase & Special Motors", "100 PYQs (Induction)"),
        StudyWeek(6, 1, "Electrical Machines", "Synchronous Generators & Motors (Armature Reaction, V-Curves)", "Subject Test (Machines)"),
        StudyWeek(7, 1, "Power Systems", "Transmission Line Parameters, Performance, Cables, Insulators", "100 PYQs (T&D)"),
        StudyWeek(8, 1, "Power Systems", "Per-Unit System, Symmetrical & Unsymmetrical Faults", "Backlog + Revision (Wks 5-8)"),
        StudyWeek(9, 1, "Power Systems", "Load Flow, Stability, Economic Dispatch, Switchgear & Protection", "Subject Test (Power Systems)"),
        StudyWeek(10, 1, "Measurements", "Error Analysis, PMMC/MI/Electrodynamometer, Power Measurement", "100 PYQs (Instruments)"),
        StudyWeek(11, 1, "Measurements", "AC/DC Bridges, Energy Meters, CRO, CTs/PTs, Transducers", "Subject Test (Measurements)"),
        StudyWeek(12, 1, "Control Systems", "Transfer Functions, Block Diagrams, Time Response, Routh-Hurwitz", "Backlog + Revision (Wks 9-12)"),
        StudyWeek(13, 1, "Control Systems", "Root Locus, Bode/Nyquist/Polar Plots, State Space Analysis", "Subject Test (Control)"),
        StudyWeek(14, 1, "Power Electronics", "Power Devices (SCR/MOSFET/IGBT), Rectifiers, Choppers, Inverters", "Subject Test (Power Elec.)"),
        StudyWeek(15, 2, "Analog Electronics", "Diodes, BJT/MOSFET Biasing, Op-Amps, Oscillators", "Subject Test (Analog)"),
        StudyWeek(16, 2, "Digital & Microprocessors", "Boolean Algebra, Combinational & Sequential Circuits, 8085 Basics", "Backlog + Revision (Wks 13-16)"),
        StudyWeek(17, 2, "Signals & Systems", "Classification, Fourier/Laplace/Z-Transforms, LTI Systems", "80 PYQs + Formula Sheet"),
        StudyWeek(18, 2, "EMFT & Materials", "Electrostatics, Magnetostatics, Maxwell's Eq., Magnetic/Insulating Materials", "Subject Test (EMFT/Materials)"),
        StudyWeek(19, 2, "Utilization & Estimation", "Illumination, Electric Heating/Welding, Traction, Earthing & IE Rules", "100 PYQs (Direct factuals)"),
        StudyWeek(20, 2, "Engg. Maths & Non-Tech", "Linear Algebra, Calculus, Differential Eq., Probability + State GK/GS", "Backlog + Full Syllabus Audit"),
        StudyWeek(21, 3, "Core Revision", "Revise Tier 1 short notes + solve mixed 50-MCQ timed sets", "2 Full-Length Mock Tests + Analysis"),
        StudyWeek(22, 3, "Weak-Area Repair", "Re-solve all Mistake Notebook questions + Tier 2 revision", "2 Full-Length Mock Tests + Analysis"),
        StudyWeek(23, 3, "Speed & Accuracy", "Practice State-specific PYQ papers (last 5 years) under timer", "2 Full-Length Mock Tests + Analysis"),
        StudyWeek(24, 3, "Final Polish", "Rapid formula sheet scans + Non-Tech current affairs/GK", "1 Final Mock (Sat) + Light Rest (Sun)")
    )

    fun defaultDailyBlocks(): List<DailyBlock> = listOf(
        DailyBlock("morning", "Early Morning (Before Office)", "1.5 hrs", "Watch PW VOD lectures (1.5x-1.75x) + annotate PDF notes"),
        DailyBlock("commute", "Commute / Lunch Break", "30 mins", "Revise formula sheets, short notes, or solve 10-15 MCQs"),
        DailyBlock("evening", "Evening / Night (After Dinner)", "1.0 hr", "Solve topic-wise PYQs on morning topics")
    )

    fun getStartDate(context: Context): LocalDate {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val saved = prefs.getString(KEY_START_DATE, null)
        return if (saved != null) {
            try { LocalDate.parse(saved) } catch (e: Exception) { LocalDate.now() }
        } else {
            val today = LocalDate.now()
            prefs.edit().putString(KEY_START_DATE, today.toString()).apply()
            today
        }
    }

    fun saveStartDate(context: Context, date: LocalDate) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putString(KEY_START_DATE, date.toString()).apply()
    }

    fun getDueDate(startDate: LocalDate, weekNumber: Int): LocalDate {
        return startDate.plusDays((weekNumber * 7L) - 1L)
    }

    fun isWeekFailed(week: StudyWeek, startDate: LocalDate, today: LocalDate = LocalDate.now()): Boolean {
        val due = getDueDate(startDate, week.week)
        return !week.isCompleted && today.isAfter(due)
    }

    fun loadWeeks(context: Context): List<StudyWeek> {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_WEEKS, null) ?: return defaultWeeks()
        return try {
            val arr = JSONArray(raw)
            val list = mutableListOf<StudyWeek>()
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                list.add(
                    StudyWeek(
                        week = obj.getInt("week"),
                        phase = obj.getInt("phase"),
                        subject = obj.getString("subject"),
                        topics = obj.getString("topics"),
                        weekendTarget = obj.getString("weekendTarget"),
                        vodDone = obj.optBoolean("vodDone", false),
                        pyqDone = obj.optBoolean("pyqDone", false),
                        weekendDone = obj.optBoolean("weekendDone", false),
                        hoursLogged = obj.optDouble("hoursLogged", 0.0),
                        movedToBacklog = obj.optBoolean("movedToBacklog", false)
                    )
                )
            }
            if (list.size == 24) list else defaultWeeks()
        } catch (e: Exception) {
            defaultWeeks()
        }
    }

    fun saveWeeks(context: Context, weeks: List<StudyWeek>) {
        val arr = JSONArray()
        for (w in weeks) {
            val obj = JSONObject().apply {
                put("week", w.week)
                put("phase", w.phase)
                put("subject", w.subject)
                put("topics", w.topics)
                put("weekendTarget", w.weekendTarget)
                put("vodDone", w.vodDone)
                put("pyqDone", w.pyqDone)
                put("weekendDone", w.weekendDone)
                put("hoursLogged", w.hoursLogged)
                put("movedToBacklog", w.movedToBacklog)
            }
            arr.put(obj)
        }
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putString(KEY_WEEKS, arr.toString()).apply()
    }

    fun loadDailyBlocks(context: Context): Pair<List<DailyBlock>, Int> {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val todayStr = LocalDate.now().toString()
        val savedDate = prefs.getString(KEY_DAILY_DATE, null)
        var streak = prefs.getInt(KEY_STREAK, 0)

        if (savedDate != todayStr) {
            // New day: reset checkboxes
            prefs.edit()
                .putString(KEY_DAILY_DATE, todayStr)
                .remove(KEY_DAILY_BLOCKS)
                .apply()
            return Pair(defaultDailyBlocks(), streak)
        }

        val raw = prefs.getString(KEY_DAILY_BLOCKS, null) ?: return Pair(defaultDailyBlocks(), streak)
        return try {
            val arr = JSONArray(raw)
            val defaults = defaultDailyBlocks()
            val list = defaults.mapIndexed { idx, def ->
                val done = if (idx < arr.length()) arr.getBoolean(idx) else false
                def.copy(done = done)
            }
            Pair(list, streak)
        } catch (e: Exception) {
            Pair(defaultDailyBlocks(), streak)
        }
    }

    fun saveDailyBlocks(context: Context, blocks: List<DailyBlock>, streak: Int) {
        val arr = JSONArray()
        blocks.forEach { arr.put(it.done) }
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_DAILY_DATE, LocalDate.now().toString())
            .putString(KEY_DAILY_BLOCKS, arr.toString())
            .putInt(KEY_STREAK, streak)
            .apply()
    }
}
