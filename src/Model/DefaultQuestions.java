package Model;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * המאגר ההתחלתי: 52 שאלות באנגלית שכתבו חברי הצוות, לפחות 10 בכל רמה, מחומר הקורס – Agile/Scrum, MVC, תבניות עיצוב, QA ותכן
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

        // ---- נימר זיאד: 3 קלות, 4 בינוניות, 3 קשות (51 ו-52 נוספו באיטרציה 3)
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
        add(list, 51, m, "In Scrum, what is the Definition of Done?", 4,
                "The date on which the current Sprint ends", "The list of Backlog items the team chose for the current Sprint",
                "The Product Owner's approval of the whole product at the end of the project",
                "A shared checklist that every Backlog item must meet before it counts as finished, for example reviewed, tested and merged");
        add(list, 52, h, "To check whether new tests really protect a rule, a reviewer changes one line of the code on purpose and runs the tests again. Five tests now fail. What is this technique, and what does the result show?", 1,
                "Mutation testing; the tests catch this fault, so they really check the rule",
                "Regression testing; the change broke features that worked before, so it must be reverted",
                "Mutation testing; the tests are wrong, because they should still pass after a one-line change",
                "Smoke testing; the build is unstable, so the code cannot be tested further");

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

        // ---- נור אלדין חטיב, איטרציה 3: 3 קלות, 4 בינוניות, 3 קשות (תחזוקה, דרישות, סקרים, ארכיטקטורה, בדיקות, שיטות פיתוח)
        add(list, 31, e, "After the game is delivered, the lab computers move from Java 17 to Java 21, and the team changes the code so it still runs. What type of maintenance is this?", 2,
                "Corrective maintenance", "Adaptive maintenance", "Perfective maintenance", "Preventive maintenance");
        add(list, 32, e, "Which of these is a non-functional requirement for the Ludo game?", 3,
                "A pawn leaves the castle only when the die shows 6", "The admin can add, edit and delete questions in the bank", "The question window opens within 1 second after the pawn stops", "A wrong answer moves the pawn back by 1, 2 or 3 squares");
        add(list, 33, e, "In a code inspection, what is the main job of the Moderator?", 1,
                "Plans and leads the meeting, and makes sure defects are recorded", "Fixes the defects during the meeting so nothing is forgotten", "Reads the code aloud to the team, line by line", "Signs the release and sends it to the customer");
        add(list, 34, m, "Game.move() is 200 lines long. Nothing is broken, but before the next feature the team splits it into small methods without changing what it does. What is this?", 4,
                "Reverse engineering, a type of adaptive maintenance", "Regression testing, a type of perfective maintenance", "Re-engineering, a type of corrective maintenance", "Refactoring, a type of preventive maintenance");
        add(list, 35, m, "Checking with the customer that the SRS describes what they really need (are we building the right product?) is called:", 1,
                "Requirements validation", "Requirements verification", "Unit testing", "Configuration management");
        add(list, 36, m, "The game screen and the admin wizard never talk to each other. Both only read and write the same questions database. Which architectural pattern is this?", 3,
                "Pipe and filter", "Client-server", "Repository", "Peer-to-peer");
        add(list, 37, m, "Which activity is part of every loop of Boehm's Spiral model, but is not a phase of the Waterfall model?", 2,
                "A working version is delivered to the customer", "Risks are assessed and actions are planned to reduce them", "All the code is written again from scratch", "The team holds a Daily Scrum");
        add(list, 38, h, "The Ludo code keeps getting harder to change after every iteration, unless the team spends time on simplifying it. Which of Lehman's laws describes this?", 4,
                "Continuing change", "Conservation of familiarity", "Self regulation", "Increasing complexity");
        add(list, 39, h, "During an inspection, the team finds a defect in the login code. According to inspection rules, what should happen in the meeting?", 2,
                "The author fixes it on the spot, so the meeting can continue", "It is recorded, but how to fix it is not discussed", "The team votes on the best fix and writes it down", "The meeting stops until the author fixes it");
        add(list, 40, h, "A unit test must check that a 60-second login block ends, without waiting 60 real seconds. What is the best way?", 3,
                "Call Thread.sleep(60000) inside the test and wait", "Turn the block off completely while tests run", "Give the class a fake clock from outside, in the test", "Skip it in JUnit and test it only by hand");

        // ---- Waseem Abu Fanna, iteration 3: 4 easy, 4 medium, 2 hard (development methods, requirements, reviews, architecture, testing, maintenance)
        add(list, 41, e, "Compared with developing in iterations, like the three iterations of this project, what is the main weakness of the Waterfall model?", 2,
                "It has no phase for writing requirements, so the team starts coding without an SRS", "The customer sees working software only at the end, so a wrong requirement is found late", "Tests cannot be written in it, because every phase must end before the next one is allowed to start", "It only suits a team of one person, because two people cannot share one phase");
        add(list, 42, h, "Which of these projects should be developed with a plan-driven process rather than an agile one?", 3,
                "A small team that sits in one room and can talk about every change every day", "A game whose requirements are expected to change after every demo to the customer", "A safety-critical system that a regulator must approve from a full specification first", "A project whose customer is available every day to try each new version and give feedback");
        add(list, 43, m, "Every requirement in our SRS has an ID (for example FR-16), and every test names the requirement it checks (JU-W01 checks FR-16). What does this give the team?", 4,
                "The game runs faster, because each test only checks one requirement", "No reviews are needed any more, because every test already names the requirement that it checks", "Every requirement has exactly one test, so the number of tests is always known", "Traceability: if FR-16 changes, the team finds every test and part of the code linked to it");
        add(list, 44, e, "In Exercise 3 we built a prototype of the game before writing the code. Why does a prototype help when collecting requirements?", 1,
                "Users react to something they can see, so requirements they could not explain in words come up", "It can be given to the customer instead of the final system, which saves most of the development time", "It replaces the requirements document, so the team does not need to write an SRS", "It proves that the final code will run fast, because it uses the same screens");
        add(list, 45, m, "What is the main difference between a walkthrough and an inspection?", 2,
                "A walkthrough checks only documents, and an inspection checks only code, so they never overlap", "An inspection is formal, with set roles, a checklist and a defect log; the author leads a walkthrough", "A walkthrough is done only after the system is delivered, and an inspection only before coding", "In an inspection the author fixes each defect during the meeting; in a walkthrough they are only listed");
        add(list, 46, e, "Why can a review find some defects earlier than testing can?", 4,
                "A review runs the program automatically on many inputs, faster than a tester", "Reviews are done only after delivery, when all the defects have already appeared in real use", "A review replaces all the tests, so there is nothing left for testing to find", "A review can check documents such as the SRS and the design before any code exists");
        add(list, 47, e, "In Ludo Zebra, the class QuestionBank checks that no level is left with fewer than 10 questions, and saves every change. Which part of MVC does it belong to?", 3,
                "View, because the message the admin sees on the screen comes from it", "Controller, because it runs when the admin clicks Delete in the wizard and decides what happens", "Model, because it holds the data and its rules and knows nothing about the screens", "None of them, because a class that only checks rules is outside MVC");
        add(list, 48, h, "Code: int y = 0; if (x > 0) { y = 1; } return y; There is only one test, with x = 5. What coverage does it reach?", 1,
                "Full statement coverage, but not full branch coverage", "Full branch coverage, but not full statement coverage", "Both full statement coverage and full branch coverage", "Neither statement coverage nor branch coverage");
        add(list, 49, m, "The team runs the full JAR on Windows, plays a whole game to the winner screen, and checks that it was saved in the history. Which test level is this?", 3,
                "Unit testing", "Integration testing", "System testing", "Acceptance testing");
        add(list, 50, m, "Most of the money spent on maintaining a system after it is delivered goes to which kind of change?", 4,
                "Fixing bugs that users report after the delivery", "Moving the system to a new operating system or a newer version of Java", "Writing and updating the documentation of the code", "Adding or changing functionality, because the requirements change");

        return Collections.unmodifiableList(list);
    }

    /** @param correct התשובה הנכונה, 1 עד 4 (כמו בקובץ) */
    private static void add(List<Question> list, int id, QuestionLevel level, String text, int correct,
                            String a1, String a2, String a3, String a4) {
        list.add(QuestionFactory.forLevel(level).create(id, text, Arrays.asList(a1, a2, a3, a4), correct - 1));
    }
}
