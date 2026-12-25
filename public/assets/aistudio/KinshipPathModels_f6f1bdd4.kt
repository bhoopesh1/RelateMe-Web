package com.example.domain.model

/**
 * Structured deterministic kinship keys preserving branch (paternal vs maternal),
 * seniority (elder vs younger), gender, and biological/adoptive/step/custom modifiers.
 */
enum class KinshipKey(val defaultEnglishTitle: String, val structuralChain: String) {
    SELF("Self", "Self"),

    // Direct
    FATHER("Father", "Father"),
    MOTHER("Mother", "Mother"),
    ADOPTIVE_FATHER("Adoptive Father", "Adoptive Father"),
    ADOPTIVE_MOTHER("Adoptive Mother", "Adoptive Mother"),
    FOSTER_FATHER("Foster Father", "Foster Father"),
    FOSTER_MOTHER("Foster Mother", "Foster Mother"),
    STEP_FATHER("Stepfather", "Mother's Husband"),
    STEP_MOTHER("Stepmother", "Father's Wife"),
    SON("Son", "Son"),
    DAUGHTER("Daughter", "Daughter"),
    ADOPTIVE_SON("Adoptive Son", "Adoptive Son"),
    ADOPTIVE_DAUGHTER("Adoptive Daughter", "Adoptive Daughter"),
    FOSTER_SON("Foster Son", "Foster Son"),
    FOSTER_DAUGHTER("Foster Daughter", "Foster Daughter"),
    FOSTER_CHILD("Foster Child", "Foster Child"),
    STEP_SON("Stepson", "Spouse's Son"),
    STEP_DAUGHTER("Stepdaughter", "Spouse's Daughter"),

    // Siblings
    ELDER_BROTHER("Elder Brother", "Elder Brother"),
    YOUNGER_BROTHER("Younger Brother", "Younger Brother"),
    BROTHER("Brother", "Brother"),
    ELDER_SISTER("Elder Sister", "Elder Sister"),
    YOUNGER_SISTER("Younger Sister", "Younger Sister"),
    SISTER("Sister", "Sister"),
    HALF_BROTHER("Half-Brother", "Half-Brother"),
    HALF_SISTER("Half-Sister", "Half-Sister"),
    STEP_BROTHER("Stepbrother", "Parent's Spouse's Son"),
    STEP_SISTER("Stepsister", "Parent's Spouse's Daughter"),

    // Partnerships
    HUSBAND("Husband", "Husband"),
    WIFE("Wife", "Wife"),
    SPOUSE("Spouse", "Spouse"),
    FORMER_HUSBAND("Former Husband", "Former Husband"),
    FORMER_WIFE("Former Wife", "Former Wife"),
    FORMER_SPOUSE("Former Spouse", "Former Spouse"),

    // Grandparents & Great-grandparents
    PATERNAL_GRANDFATHER("Paternal Grandfather", "Father's Father"),
    PATERNAL_GRANDMOTHER("Paternal Grandmother", "Father's Mother"),
    MATERNAL_GRANDFATHER("Maternal Grandfather", "Mother's Father"),
    MATERNAL_GRANDMOTHER("Maternal Grandmother", "Mother's Mother"),
    GREAT_GRANDFATHER("Great-Grandfather", "Grandparent's Father"),
    GREAT_GRANDMOTHER("Great-Grandmother", "Grandparent's Mother"),
    GREAT_GREAT_GRANDFATHER("Great-Great-Grandfather", "Great-Grandparent's Father"),
    GREAT_GREAT_GRANDMOTHER("Great-Great-Grandmother", "Great-Grandparent's Mother"),
    GRANDSON("Grandson", "Child's Son"),
    GRANDDAUGHTER("Granddaughter", "Child's Daughter"),
    GREAT_GRANDSON("Great-Grandson", "Grandchild's Son"),
    GREAT_GRANDDAUGHTER("Great-Granddaughter", "Grandchild's Daughter"),
    GRANDSON_IN_LAW("Grandson-in-Law", "Granddaughter's Husband"),
    GRANDDAUGHTER_IN_LAW("Granddaughter-in-Law", "Grandson's Wife"),
    STEP_GRANDFATHER("Step-Grandfather", "Parent's Stepfather"),
    STEP_GRANDMOTHER("Step-Grandmother", "Parent's Stepmother"),

    // Uncles & Aunts (preserving elder/younger and paternal/maternal)
    PATERNAL_ELDER_UNCLE("Paternal Uncle (Elder)", "Father's Elder Brother"),
    PATERNAL_YOUNGER_UNCLE("Paternal Uncle (Younger)", "Father's Younger Brother"),
    PATERNAL_UNCLE("Paternal Uncle", "Father's Brother"),
    PATERNAL_AUNT("Paternal Aunt", "Father's Sister"),
    PATERNAL_UNCLE_WIFE_ELDER("Aunt (Father's Elder Brother's Wife)", "Father's Elder Brother's Wife"),
    PATERNAL_UNCLE_WIFE_YOUNGER("Aunt (Father's Younger Brother's Wife)", "Father's Younger Brother's Wife"),
    PATERNAL_AUNT_HUSBAND("Uncle (Father's Sister's Husband)", "Father's Sister's Husband"),

    MATERNAL_UNCLE("Maternal Uncle", "Mother's Brother"),
    MATERNAL_UNCLE_WIFE("Aunt (Mother's Brother's Wife)", "Mother's Brother's Wife"),
    MATERNAL_ELDER_AUNT("Maternal Aunt (Elder)", "Mother's Elder Sister"),
    MATERNAL_YOUNGER_AUNT("Maternal Aunt (Younger)", "Mother's Younger Sister"),
    MATERNAL_AUNT("Maternal Aunt", "Mother's Sister"),
    MATERNAL_AUNT_HUSBAND("Uncle (Mother's Sister's Husband)", "Mother's Sister's Husband"),

    GREAT_UNCLE("Great-Uncle", "Grandparent's Brother"),
    GREAT_AUNT("Great-Aunt", "Grandparent's Sister"),
    GREAT_UNCLE_WIFE("Great-Aunt (Great-Uncle's Wife)", "Grandparent's Brother's Wife"),
    GREAT_AUNT_HUSBAND("Great-Uncle (Great-Aunt's Husband)", "Grandparent's Sister's Husband"),

    // Cousins & Extended Collateral
    PATERNAL_PARALLEL_COUSIN_MALE("Paternal Cousin (Brother)", "Father's Brother's Son"),
    PATERNAL_PARALLEL_COUSIN_FEMALE("Paternal Cousin (Sister)", "Father's Brother's Daughter"),
    MATERNAL_PARALLEL_COUSIN_MALE("Maternal Cousin (Brother)", "Mother's Sister's Son"),
    MATERNAL_PARALLEL_COUSIN_FEMALE("Maternal Cousin (Sister)", "Mother's Sister's Daughter"),
    CROSS_COUSIN_MALE("Cross-Cousin (Male)", "Father's Sister's / Mother's Brother's Son"),
    CROSS_COUSIN_FEMALE("Cross-Cousin (Female)", "Father's Sister's / Mother's Brother's Daughter"),
    COUSIN_MALE("Cousin (Brother)", "Parent's Sibling's Son"),
    COUSIN_FEMALE("Cousin (Sister)", "Parent's Sibling's Daughter"),
    COUSIN("Cousin", "Parent's Sibling's Child"),
    COUSIN_IN_LAW_MALE("Cousin-in-Law (Cousin's Husband)", "Cousin's Husband"),
    COUSIN_IN_LAW_FEMALE("Cousin-in-Law (Cousin's Wife)", "Cousin's Wife"),
    FIRST_COUSIN_ONCE_REMOVED_UP_MALE("Uncle (Parent's Male Cousin)", "Parent's Male Cousin"),
    FIRST_COUSIN_ONCE_REMOVED_UP_FEMALE("Aunt (Parent's Female Cousin)", "Parent's Female Cousin"),
    FIRST_COUSIN_ONCE_REMOVED_UP("Parent's Cousin", "Parent's Cousin"),
    FIRST_COUSIN_ONCE_REMOVED_DOWN_MALE("Nephew (Cousin's Son)", "Cousin's Son"),
    FIRST_COUSIN_ONCE_REMOVED_DOWN_FEMALE("Niece (Cousin's Daughter)", "Cousin's Daughter"),
    FIRST_COUSIN_ONCE_REMOVED_DOWN("Cousin's Child", "Cousin's Child"),
    SECOND_COUSIN_MALE("Second Cousin (Brother)", "Grandparent's Sibling's Grandson"),
    SECOND_COUSIN_FEMALE("Second Cousin (Sister)", "Grandparent's Sibling's Granddaughter"),
    SECOND_COUSIN("Second Cousin", "Grandparent's Sibling's Grandchild"),

    // Nephews & Nieces
    NEPHEW("Nephew", "Sibling's Son"),
    NIECE("Niece", "Sibling's Daughter"),
    NEPHEW_WIFE("Niece-in-Law (Nephew's Wife)", "Sibling's Son's Wife"),
    NIECE_HUSBAND("Nephew-in-Law (Niece's Husband)", "Sibling's Daughter's Husband"),
    GRAND_NEPHEW("Grand-Nephew", "Sibling's Grandson"),
    GRAND_NIECE("Grand-Niece", "Sibling's Granddaughter"),

    // In-Laws & Affinal Family
    FATHER_IN_LAW("Father-in-Law", "Spouse's Father"),
    MOTHER_IN_LAW("Mother-in-Law", "Spouse's Mother"),
    SPOUSE_GRANDFATHER("Grandfather-in-Law", "Spouse's Grandfather"),
    SPOUSE_GRANDMOTHER("Grandmother-in-Law", "Spouse's Grandmother"),
    SPOUSE_UNCLE("Uncle-in-Law (Spouse's Uncle)", "Spouse's Parent's Brother"),
    SPOUSE_AUNT("Aunt-in-Law (Spouse's Aunt)", "Spouse's Parent's Sister"),
    SPOUSE_COUSIN_MALE("Cousin-in-Law (Spouse's Male Cousin)", "Spouse's Male Cousin"),
    SPOUSE_COUSIN_FEMALE("Cousin-in-Law (Spouse's Female Cousin)", "Spouse's Female Cousin"),
    SPOUSE_COUSIN("Cousin-in-Law (Spouse's Cousin)", "Spouse's Cousin"),
    SPOUSE_NEPHEW("Nephew-in-Law (Spouse's Nephew)", "Spouse's Sibling's Son"),
    SPOUSE_NIECE("Niece-in-Law (Spouse's Niece)", "Spouse's Sibling's Daughter"),
    SPOUSE_ELDER_BROTHER("Brother-in-Law (Spouse's Elder Brother)", "Spouse's Elder Brother"),
    SPOUSE_YOUNGER_BROTHER("Brother-in-Law (Spouse's Younger Brother)", "Spouse's Younger Brother"),
    BROTHER_IN_LAW("Brother-in-Law", "Spouse's Brother / Sister's Husband"),
    SPOUSE_ELDER_SISTER("Sister-in-Law (Spouse's Elder Sister)", "Spouse's Elder Sister"),
    SPOUSE_YOUNGER_SISTER("Sister-in-Law (Spouse's Younger Sister)", "Spouse's Younger Sister"),
    SISTER_IN_LAW("Sister-in-Law", "Spouse's Sister / Brother's Wife"),
    CO_BROTHER("Co-Brother (Spouse's Sister's Husband)", "Spouse's Sister's Husband"),
    CO_SISTER("Co-Sister (Spouse's Brother's Wife)", "Spouse's Brother's Wife"),
    SON_IN_LAW("Son-in-Law", "Daughter's Husband"),
    DAUGHTER_IN_LAW("Daughter-in-Law", "Son's Wife"),
    CO_FATHER_IN_LAW("Co-Father-in-Law", "Child's Spouse's Father"),
    CO_MOTHER_IN_LAW("Co-Mother-in-Law", "Child's Spouse's Mother"),
    CO_PARENT_IN_LAW("Co-Parent-in-Law (Sambandhi)", "Child's Spouse's Parent"),
    CHILD_SPOUSE_BROTHER("Brother-in-Law (Child's Spouse's Brother)", "Child's Spouse's Brother"),
    CHILD_SPOUSE_SISTER("Sister-in-Law (Child's Spouse's Sister)", "Child's Spouse's Sister"),
    CHILD_SPOUSE_SIBLING("Child's Spouse's Sibling", "Child's Spouse's Sibling"),
    SIBLING_FATHER_IN_LAW("Father-in-Law (Sibling's Father-in-Law)", "Sibling's Spouse's Father"),
    SIBLING_MOTHER_IN_LAW("Mother-in-Law (Sibling's Mother-in-Law)", "Sibling's Spouse's Mother"),
    SIBLING_PARENT_IN_LAW("Sibling's Parent-in-Law", "Sibling's Spouse's Parent"),
    SIBLING_SPOUSE_BROTHER("Brother-in-Law (Sibling's Spouse's Brother)", "Sibling's Spouse's Brother"),
    SIBLING_SPOUSE_SISTER("Sister-in-Law (Sibling's Spouse's Sister)", "Sibling's Spouse's Sister"),
    SIBLING_SPOUSE_SIBLING("Sibling's Spouse's Sibling", "Sibling's Spouse's Sibling"),

    // Guardianship & Custom & Extended
    GUARDIAN_MALE("Guardian (Male)", "Male Legal / Care Guardian"),
    GUARDIAN_FEMALE("Guardian (Female)", "Female Legal / Care Guardian"),
    GUARDIAN("Guardian", "Legal / Care Guardian"),
    WARD_MALE("Ward (Male)", "Male Under Guardianship"),
    WARD_FEMALE("Ward (Female)", "Female Under Guardianship"),
    WARD("Ward", "Person Under Guardianship"),
    CUSTOM("Custom Relation", "Custom Connection"),
    EXTENDED_RELATIVE("Extended Relative", "Multi-hop Kinship Path"),
    NO_VISIBLE_CONNECTION("No Visible Connection", "No Visible Connection")
}

data class KinshipStep(
    val fromPersonId: String,
    val toPersonId: String,
    val relationshipId: String,
    val stepTitle: String,
    val relationshipType: RelationshipType,
    val biologicalStatus: BiologicalStatus,
    val partnershipStatus: PartnershipStatus = PartnershipStatus.NONE,
    val customLabel: String = "",
)

data class ResolvedRelation(
    val kinshipKey: KinshipKey,
    val displayTitle: String,
    val chainDescription: String,
    val explanation: String,
    val steps: List<KinshipStep>,
    val biologicalModifier: String = "",
    val customColorToken: EdgeColorToken? = null,
    val customLineStyle: EdgeLineStyle? = null,
    val missingLinkHint: String? = null,
    val priorityScore: Int = 100,
    val customRelationId: String? = null,
    val customForwardOrInverseLabel: String? = null,
    val needsAgeOrderConfirmation: Boolean = false,
    val customTitleOverrideId: String? = null,
    val autoDetectedTitle: String? = null,
)

data class DeletionImpactPreview(
    val person: Person,
    val affectedRelationships: List<Relationship>,
    val affectedTrees: List<FamilyTree>,
    val orphanedConnectionsWarning: String?,
)

data class ProposedRelativeNode(
    val tempId: String,
    val fullName: String,
    val gender: Gender,
    val birthOrder: BirthOrder = BirthOrder.UNKNOWN,
    val matchedExistingPerson: Person? = null,
)

data class ProposedEdge(
    val fromId: String,
    val toId: String,
    val type: RelationshipType,
    val biologicalStatus: BiologicalStatus = BiologicalStatus.BIOLOGICAL,
    val customLabel: String = "",
)

data class ProposedGraphChanges(
    val summary: String,
    val sourceSentence: String,
    val usedAi: Boolean,
    val referencePerson: Person?,
    val newPersons: List<ProposedRelativeNode>,
    val proposedEdges: List<ProposedEdge>,
    val duplicateWarnings: List<String>,
    val contradictionWarnings: List<String>,
)
