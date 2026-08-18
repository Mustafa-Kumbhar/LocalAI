package com.example.localai.medical

object MedicalKeywords {

    // General Medical
    private val GENERAL_MEDICAL = setOf(
        "medical", "medicine", "health", "healthcare", "clinical",
        "clinical medicine", "patient", "doctor", "physician",
        "diagnosis", "diagnostic", "symptom", "symptoms", "disease",
        "disorder", "condition", "illness", "syndrome", "treatment",
        "therapy", "management", "prevention", "prognosis",
        "screening", "monitoring", "follow-up", "clinical assessment"
    )

    // Medicines / Drugs
    private val MEDICINES_DRUGS = setOf(
        "medicine", "medication", "drug", "drugs", "pharmaceutical",
        "pharma", "prescription", "otc", "over the counter",
        "active ingredient", "inactive ingredient", "generic",
        "brand", "branded medicine", "formulation", "dosage form",
        "strength", "dose", "dosage", "regimen", "frequency",
        "route", "administration", "indication", "contraindication",
        "warning", "precaution", "adverse effect", "side effect",
        "drug interaction", "drug-drug interaction",
        "drug-food interaction", "allergy", "overdose", "toxicity",
        "withdrawal", "half life", "bioavailability",
        "pharmacokinetics", "pharmacodynamics"
    )

    // Drug Classes
    private val DRUG_CLASSES = setOf(
        "antibiotic", "antibiotics", "antiviral", "antivirals",
        "antifungal", "antifungals", "antiparasitic",
        "analgesic", "analgesics", "antipyretic", "antipyretics",
        "nsaid", "nsaids", "opioid", "opioids",
        "antihistamine", "antihistamines", "antacid", "antacids",
        "ppi", "h2 blocker", "antidiabetic", "insulin",
        "antihypertensive", "beta blocker", "ace inhibitor",
        "arb", "calcium channel blocker", "diuretic",
        "anticoagulant", "antiplatelet", "statin",
        "corticosteroid", "immunosuppressant", "antidepressant",
        "antipsychotic", "anxiolytic", "sedative",
        "anticonvulsant", "bronchodilator", "mucolytic",
        "expectorant", "decongestant"
    )

    // Pharmacology
    private val PHARMACOLOGY = setOf(
        "pharmacology", "pharmacological", "pharmacokinetics",
        "pharmacodynamics", "mechanism of action", "moa",
        "receptor", "agonist", "antagonist", "enzyme",
        "inhibitor", "metabolism", "absorption", "distribution",
        "elimination", "clearance", "half-life", "half life",
        "cmax", "tmax", "auc", "protein binding",
        "bioavailability", "drug concentration",
        "therapeutic range", "therapeutic index"
    )

    // Diseases / Conditions
    private val DISEASES = setOf(
        "disease", "disorder", "infection", "inflammation",
        "cancer", "tumor", "tumour", "carcinoma", "diabetes",
        "hypertension", "hypotension", "asthma", "copd",
        "pneumonia", "bronchitis", "arthritis", "osteoporosis",
        "migraine", "epilepsy", "depression", "anxiety",
        "heart disease", "cardiovascular", "renal", "kidney",
        "hepatic", "liver", "gastric", "gastrointestinal",
        "neurological", "respiratory", "endocrine",
        "dermatological", "infectious disease"
    )

    // Symptoms
    private val SYMPTOMS = setOf(
        "pain", "fever", "cough", "cold", "headache", "migraine",
        "dizziness", "vertigo", "nausea", "vomiting", "diarrhea",
        "constipation", "fatigue", "weakness", "swelling", "edema",
        "rash", "itching", "inflammation", "bleeding",
        "shortness of breath", "dyspnea", "chest pain",
        "abdominal pain", "back pain", "joint pain", "muscle pain",
        "palpitations", "insomnia", "loss of appetite"
    )

    // Diagnosis / Investigations
    private val DIAGNOSIS_INVESTIGATIONS = setOf(
        "diagnosis", "diagnostic", "test", "medical test",
        "lab test", "laboratory", "blood test", "urine test",
        "cbc", "hb", "hemoglobin", "wbc", "rbc", "platelets",
        "glucose", "hba1c", "cholesterol", "ldl", "hdl",
        "triglycerides", "creatinine", "urea", "lft", "kft",
        "electrolytes", "crp", "esr", "ecg", "ekg", "x-ray",
        "ct scan", "mri", "ultrasound", "biopsy", "pathology",
        "histopathology", "culture", "sensitivity"
    )

    // Clinical Terms
    private val CLINICAL_TERMS = setOf(
        "clinical", "clinical trial", "clinical study",
        "evidence", "evidence based", "guideline", "protocol",
        "standard of care", "efficacy", "effectiveness", "safety",
        "tolerability", "clinical outcome", "endpoint",
        "primary endpoint", "secondary endpoint", "randomized",
        "controlled trial", "placebo", "double blind",
        "meta analysis", "systematic review"
    )

    // Patient Related
    private val PATIENT_TERMS = setOf(
        "patient", "patient history", "medical history",
        "family history", "age", "weight", "pregnancy",
        "breastfeeding", "renal impairment", "hepatic impairment",
        "kidney disease", "liver disease", "elderly", "pediatric",
        "paediatric", "children", "adult", "geriatric",
        "comorbidity", "allergy", "current medication",
        "medication history"
    )

    // Prescription
    private val PRESCRIPTION_TERMS = setOf(
        "prescription", "rx", "prescribed", "prescriber",
        "doctor prescribed", "dose", "dosage", "how many",
        "how often", "once daily", "twice daily",
        "three times daily", "before meal", "after meal",
        "with food", "without food", "morning", "evening",
        "bedtime", "duration", "course", "missed dose"
    )

    // Common Medical Abbreviations
    private val MEDICAL_ABBREVIATIONS = setOf(
        "bp", "hr", "rr", "spo2", "bmi", "ecg", "ekg",
        "cbc", "cmp", "lft", "kft", "hb", "hba1c", "rbc",
        "wbc", "mcv", "mch", "mchc", "esr", "crp", "ldl",
        "hdl", "tg", "bun", "nsaid", "ppi", "ace", "arb",
        "copd", "chf", "ckd", "aki", "uti", "uri", "gerd",
        "dvt", "pe", "mi", "cva", "cad", "af", "sob",
        "prn", "bid", "tid", "qid", "od", "bd", "po",
        "iv", "im", "sc", "sl"
    )

    // Anatomy / Physiology
    private val ANATOMY_PHYSIOLOGY = setOf(
        "anatomy", "physiology", "organ", "organs", "heart",
        "brain", "lung", "lungs", "kidney", "kidneys", "liver",
        "stomach", "intestine", "small intestine", "large intestine",
        "pancreas", "spleen", "gallbladder", "esophagus",
        "oesophagus", "blood vessel", "artery", "vein",
        "muscle", "bone", "joint", "skin", "nerve",
        "nervous system", "immune system", "endocrine system",
        "respiratory system", "digestive system", "cardiovascular system"
    )

    // Emergency / Urgent Medical
    private val EMERGENCY_TERMS = setOf(
        "emergency", "medical emergency", "urgent", "critical",
        "life threatening", "life-threatening", "heart attack",
        "stroke", "cardiac arrest", "unconscious", "seizure",
        "severe bleeding", "difficulty breathing",
        "cannot breathe", "chest pain", "severe allergic reaction",
        "anaphylaxis", "poisoning", "overdose", "trauma"
    )

    /**
     * All medical keywords merged into one Set.
     */
    val ALL_MEDICAL_KEYWORDS: Set<String> by lazy {
        (
            GENERAL_MEDICAL +
            MEDICINES_DRUGS +
            DRUG_CLASSES +
            PHARMACOLOGY +
            DISEASES +
            SYMPTOMS +
            DIAGNOSIS_INVESTIGATIONS +
            CLINICAL_TERMS +
            PATIENT_TERMS +
            PRESCRIPTION_TERMS +
            MEDICAL_ABBREVIATIONS +
            ANATOMY_PHYSIOLOGY +
            EMERGENCY_TERMS
        ).map { it.lowercase() }.toSet()
    }

    /**
     * Returns true if the query contains at least one
     * medical/medicine keyword.
     */
    fun isMedicalQuery(query: String): Boolean {
        val normalizedQuery = query
            .lowercase()
            .replace(Regex("[^a-z0-9\\s-]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()

        return ALL_MEDICAL_KEYWORDS.any { keyword ->
            normalizedQuery.contains(keyword)
        }
    }

    /**
     * Returns all matching medical keywords found in the query.
     */
    fun findMedicalKeywords(query: String): List<String> {
        val normalizedQuery = query
            .lowercase()
            .replace(Regex("[^a-z0-9\\s-]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()

        return ALL_MEDICAL_KEYWORDS
            .filter { keyword ->
                normalizedQuery.contains(keyword)
            }
            .sortedByDescending { it.length }
    }
}
