package Model;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * המאגר ההתחלתי: שאלות באנגלית שכתבו חברי הצוות, לפחות 30 ולפחות 10 בכל רמה, מחומר הקורס – Agile/Scrum, MVC, תבניות עיצוב, QA ותכן
 * תוכנה (FR-74). נכתב לקובץ השאלות בהפעלה הראשונה, ומשם המנהל עורך אותו (איטרציה 3).
 *
 * @author Mohamed Shini (Zebra) – Iteration 2, US-7 (FR-74)
 */
public final class DefaultQuestions {

    private DefaultQuestions() {
    }

    /** @return שאלות המאגר, כל אחת נוצרה דרך {@link QuestionFactory} */
    public static List<Question> all() {
        List<Question> list = new ArrayList<Question>();
        QuestionLevel e = QuestionLevel.EASY;
        QuestionLevel m = QuestionLevel.MEDIUM;
        QuestionLevel h = QuestionLevel.HARD;

        // ==== שאלות חברי הצוות (FR-74, SDP R4), באנגלית: כל אחד כתב שאלות משלו, וה-PO בדק את התשובות.
        // כל קבוצה מסומנת בשם הכותב.

        // ---- נימר זיאד: 3 קלות, 3 בינוניות, 2 קשות
        add(list, 1, e, "According to the Agile Manifesto, what is valued over comprehensive documentation?", 2,
                "A detailed project plan", "Working software", "Contract negotiation", "Tools and processes");
        add(list, 2, e, "What is the purpose of the Daily Scrum?", 3,
                "Presenting the product to the customer", "Evaluating each developer's performance",
                "Syncing the team and planning the work until the next meeting", "Writing new requirements for the Backlog");
        add(list, 3, e, "What is the main purpose of an Acceptance Test?", 2,
                "Testing a single method in isolation", "Making sure the system meets the customer's or PO's requirements",
                "Measuring how fast the code runs", "Finding compilation errors");
        add(list, 4, m, "In the Observer pattern, who keeps the list of listeners and notifies them?", 1,
                "The Subject (the observed object)", "Each Observer keeps a list of the others", "The Controller",
                "A separate static class that must be a Singleton");
        add(list, 5, m, "In MVC with Observer, how does the View know that the Model has changed?", 3,
                "The View polls the Model every few milliseconds", "The Model calls the screen class's methods directly",
                "The Model notifies registered listeners without knowing the View class",
                "The Controller copies the whole Model to the View after every click");
        add(list, 6, m, "In integration testing, what is the difference between a Stub and a Driver?", 2,
                "There is no difference; they are two names for the same thing",
                "A Stub replaces a component the unit under test calls; a Driver calls the unit under test",
                "A Stub is used only in black-box testing and a Driver only in white-box testing",
                "A Driver replaces the database and a Stub replaces the user interface");
        add(list, 7, h, "According to the Scrum Guide, who has the authority to cancel a Sprint before it ends?", 3,
                "The Scrum Master", "The development team, by majority vote", "The Product Owner",
                "The project manager in the organization");
        add(list, 8, h, "What is the main difference between Template Method and Strategy?", 2,
                "There is no difference; both swap an algorithm at runtime",
                "Template Method defines a skeleton in a base class and varies steps through inheritance; Strategy swaps a whole algorithm through composition",
                "Strategy uses only inheritance and Template Method uses only interfaces",
                "Template Method creates objects and Strategy notifies about changes");

        // ---- מוחמד שיני: 2 קלות, 3 בינוניות, 3 קשות
        add(list, 9, e, "What is the main role of the Scrum Master?", 4,
                "Writing most of the code", "Setting the priorities of the Product Backlog", "Approving the project budget",
                "Removing impediments and making sure the team follows Scrum");
        add(list, 10, e, "In software engineering, what does QA stand for?", 1,
                "Quality Assurance", "Quick Analysis", "Question and Answer", "Quality Architecture");
        add(list, 11, m, "What is the difference between the Product Backlog and the Sprint Backlog?", 4,
                "There is no difference; they are two names for the same list", "The Sprint Backlog holds all the product requirements",
                "The Product Backlog is written only at the end of the project",
                "The Product Backlog is all the work on the product; the Sprint Backlog is what was chosen for the current Sprint");
        add(list, 12, m, "Which design pattern fits building a complex object step by step?", 3,
                "Observer", "Adapter", "Builder", "Singleton");
        add(list, 13, m, "What does White Box testing examine?", 1,
                "The internal structure of the code: conditions, loops and paths", "Only the graphical interface",
                "Only the inputs and outputs from the requirements, without looking at the code", "Customer satisfaction");
        add(list, 14, h, "What problem does the Adapter pattern solve?", 4,
                "Creating a single instance of a class", "Notifying several listeners about a change of state",
                "Building a complex object step by step",
                "Making an existing class work with a different interface that the client expects");
        add(list, 15, h, "A method has two separate (not nested) if statements and no loops. What is its cyclomatic complexity?", 3,
                "1", "2", "3", "4");
        add(list, 16, h, "In IEEE 830, which property of a good requirement means it can be checked in a practical way?", 2,
                "Consistent", "Verifiable", "Complete", "Traceable");

        // ---- נור אלדין חטיב: 3 קלות, 2 בינוניות, 2 קשות
        add(list, 17, e, "What is the role of the Controller in MVC?", 2,
                "Saving the data to a file", "Receiving the user's actions and updating the Model accordingly",
                "Drawing the screen", "Holding the game rules");
        add(list, 18, e, "What happens in a Sprint Review?", 1,
                "The team presents what was completed in the Sprint and gets feedback", "The team improves its own way of working",
                "Only the tasks of the next Sprint are planned", "The code is checked line by line");
        add(list, 19, e, "What is a functional requirement?", 4,
                "A requirement about the system's response time", "A requirement about the programming language",
                "A requirement about memory size", "A requirement that describes what the system must do");
        add(list, 20, m, "What is a Pull Request on GitHub?", 3,
                "Downloading the code from the server", "Deleting an old branch",
                "A request to merge changes from one branch into another, allowing a review before the merge",
                "An automatic backup of the repository");
        add(list, 21, m, "What characterizes the Decorator pattern?", 2,
                "A class has only one instance",
                "An object wraps another object and adds behavior without changing its class",
                "Subclasses decide which object is created", "One simple interface to a complex subsystem");
        add(list, 22, h, "What does the Dependency Inversion principle in SOLID say?", 1,
                "Modules should depend on abstractions, not on concrete implementations", "Every class should have one responsibility",
                "A class should be open for extension and closed for modification",
                "A subclass should replace its base class without breaking anything");
        add(list, 23, h, "In an Inspection, who should NOT present the code to the team?", 4,
                "The moderator", "The recorder", "A reviewer from another team", "The author of the code");

        // ---- וסים אבו פנה: 2 קלות, 2 בינוניות, 3 קשות
        add(list, 24, e, "What does MVC stand for?", 3,
                "Main View Code", "Model Version Control", "Model-View-Controller", "Module-Variable-Class");
        add(list, 25, e, "What is a Sprint in Scrum?", 2,
                "A 15-minute daily meeting", "A fixed time box in which the team completes work that can be shown",
                "The product requirements document", "The list of open bugs");
        add(list, 26, m, "What is Boundary Value Analysis?", 4,
                "Testing every line of the code", "Running the code on different computers", "Testing the system under heavy load",
                "Testing values at the edges of the allowed range and just outside it");
        add(list, 27, m, "What is regression testing?", 1,
                "Re-running existing tests after a change to make sure nothing broke",
                "The first test of new code", "Performance testing under heavy load", "Testing done by the customer");
        add(list, 28, h, "What does the Single Responsibility principle in SOLID say?", 2,
                "Modules should depend on abstractions", "A class should have only one reason to change",
                "Several small interfaces are better than one large interface", "A class should be closed for modification and open for extension");
        add(list, 29, h, "What is Branch Coverage?", 3,
                "The percentage of lines the tests ran", "The number of tests in the project",
                "The percentage of outcomes (true and false) of every condition in the code that the tests ran",
                "The percentage of classes that have Javadoc");
        add(list, 30, h, "A field accepts a whole number from 1 to 100. How many equivalence classes does this input have?", 1,
                "3: less than 1, 1 to 100, more than 100", "1", "2", "100");

        return Collections.unmodifiableList(list);
    }

    /** @param correct התשובה הנכונה, 1 עד 4 (כמו בקובץ) */
    private static void add(List<Question> list, int id, QuestionLevel level, String text, int correct,
                            String a1, String a2, String a3, String a4) {
        list.add(QuestionFactory.forLevel(level).create(id, text, Arrays.asList(a1, a2, a3, a4), correct - 1));
    }
}
