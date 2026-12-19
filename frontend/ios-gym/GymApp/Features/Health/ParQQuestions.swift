import Foundation

/// The PAR-Q+ questions, with the ids the backend expects.
enum ParQQuestions {
    struct Question: Identifiable, Equatable {
        let id: String
        let text: String
    }

    static let all: [Question] = [
        Question(id: "q1_heart_condition",
                 text: "Has a doctor ever said you have a heart condition, or that you should only do physical "
                     + "activity a doctor recommends?"),
        Question(id: "q2_chest_pain_activity", text: "Do you feel pain in your chest when you do physical activity?"),
        Question(id: "q3_chest_pain_rest",
                 text: "In the past month, have you had chest pain when you were not doing physical activity?"),
        Question(id: "q4_dizziness",
                 text: "Do you lose your balance because of dizziness, or do you ever lose consciousness?"),
        Question(id: "q5_bone_joint",
                 text: "Do you have a bone or joint problem that could get worse with more physical activity?"),
        Question(id: "q6_blood_pressure_drug",
                 text: "Is a doctor currently prescribing medication for your blood pressure or a heart condition?"),
        Question(id: "q7_other_reason",
                 text: "Do you know of any other reason why you should not do physical activity?")
    ]
}
