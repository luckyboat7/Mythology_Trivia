import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Scanner;
import org.json.JSONArray;
import org.json.JSONObject;

public class MythologyTriviaGame {

    // holds on to trivia items after decodning them
    static class TriviaQuestion {
        String question;
        String correctAnswer;
        List<String> incorrectAnswers;
        String difficulty;

        TriviaQuestion(String question, String correctAnswer, List<String> incorrectAnswers, String difficulty) {
            this.question = question;
            this.correctAnswer = correctAnswer;
            this.incorrectAnswers = incorrectAnswers;
            this.difficulty = difficulty;
        }
    }

    public static void main(String[] args) throws IOException, InterruptedException {
        // creates the scanner for the entire program
        Scanner scanner = new Scanner(System.in);

        // asks user for preferences
        System.out.println("=== Mythology Trivia Game ===");
        String difficulty = promptDifficulty(scanner);
        int amount = promptQuestionCount(scanner);
        String url = buildTriviaUrl(amount, difficulty);

        // grabs questions from open trivia
        List<TriviaQuestion> questions = fetchAndParseQuestions(url);

        // exits/kills the program if no answer is given
        if (questions.isEmpty()) {
            System.out.println("No mythology questions were returned for that selection. Please try again.");
            scanner.close();
            return;
        }

        // points variables
        int score = 0;
        int correctCount = 0;

        // gives one question at a time
        for (int i = 0; i < questions.size(); i++) {
            TriviaQuestion current = questions.get(i);

            // combines right and wrong answer choices
            List<String> choices = prepareChoices(current);

            // prints out the question
            System.out.println("\nQuestion " + (i + 1) + " of " + questions.size() + " [" + current.difficulty + "]");
            System.out.println(current.question);
            for (int c = 0; c < choices.size(); c++) {
                System.out.println("  " + (c + 1) + ". " + choices.get(c));
            }

            // Convert 1-based user
            int userPick = promptChoiceNumber(scanner, choices.size());
            String selectedAnswer = choices.get(userPick - 1);

            // gives points based on diffuclty also shows correct answer if user answers incoreectly
            if (selectedAnswer.equals(current.correctAnswer)) {
                int pointsEarned = pointsForDifficulty(current.difficulty);
                score += pointsEarned;
                correctCount++;
                System.out.println("Correct! +" + pointsEarned + " points (Current Score: " + score + ")");
            } else {
                System.out.println("Incorrect. The correct answer was: " + current.correctAnswer);
            }
        }

        // displays stats and closes the scanner
        printFinalSummary(score, correctCount, questions.size());
        scanner.close();
    }

    //      input methods

    public static String promptDifficulty(Scanner scanner) {
        while (true) {
            System.out.print("Enter difficulty (easy, medium, hard): ");
            String input = scanner.nextLine().trim().toLowerCase();
            if (input.equals("easy") || input.equals("medium") || input.equals("hard")) {
                return input;
            }
            System.out.println("Invalid choice. Please type easy, medium, or hard.");
        }
    }

    public static int promptQuestionCount(Scanner scanner) {
        while (true) {
            System.out.print("How many questions (1-10)? ");
            String line = scanner.nextLine().trim();
            try {
                // insures 1 through 10 answer is valid
                int count = Integer.parseInt(line);
                if (count >= 1 && count <= 10) {
                    return count;
                }
            } catch (NumberFormatException ignored) {
                // incorrect answer form is rejected i.e anything other than a integer
            }
            System.out.println("Please enter a whole number from 1 to 10.");
        }
    }

    public static int promptChoiceNumber(Scanner scanner, int maxChoice) {
        while (true) {
            System.out.print("Select your answer (1-" + maxChoice + "): ");
            String line = scanner.nextLine().trim();
            try {
                // Allow 1 through maxChoice (handles 4 multiple-choice or 2 boolean options).
                int choice = Integer.parseInt(line);
                if (choice >= 1 && choice <= maxChoice) {
                    return choice;
                }
            } catch (NumberFormatException ignored) {
            }
            System.out.println("Please enter a number between 1 and " + maxChoice + ".");
        }
    }

    //      api and parsing methods

    public static String buildTriviaUrl(int amount, String difficulty) {
        // category=20 targets Mythology on Open Trivia DB.
        return "https://opentdb.com/api.php?amount=" + amount + "&category=20&difficulty=" + difficulty;
    }

    public static List<TriviaQuestion> fetchAndParseQuestions(String url) throws IOException, InterruptedException {
        List<TriviaQuestion> questions = new ArrayList<>();

        // sends a "GET" request
        HttpClient client = HttpClient.newHttpClient();
        HttpRequest request = HttpRequest.newBuilder(URI.create(url)).build();
        HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());

        // Stops if the fetch request fails
        if (response.statusCode() != 200) {
            System.out.println("Request failed. HTTP status code: " + response.statusCode());
            return questions;
        }

        JSONObject root = new JSONObject(response.body());
        int responseCode = root.optInt("response_code", -1);
        if (responseCode != 0) {
            System.out.println("Open Trivia DB returned response_code: " + responseCode);
            return questions;
        }

        // Extract each question object from the "results" array.
        JSONArray results = root.getJSONArray("results");
        for (int i = 0; i < results.length(); i++) {
            JSONObject item = results.getJSONObject(i);

            // Decode HTML entities so punctuation renders cleanly in the console.
            String questionText = decodeHtml(item.getString("question"));
            String correctAnswer = decodeHtml(item.getString("correct_answer"));
            String difficulty = decodeHtml(item.getString("difficulty"));

            // Collect and decode all incorrect answer choices.
            JSONArray incorrectArray = item.getJSONArray("incorrect_answers");
            List<String> incorrectAnswers = new ArrayList<>();
            for (int j = 0; j < incorrectArray.length(); j++) {
                incorrectAnswers.add(decodeHtml(incorrectArray.getString(j)));
            }

            questions.add(new TriviaQuestion(questionText, correctAnswer, incorrectAnswers, difficulty));
        }

        return questions;
    }

    public static String decodeHtml(String text) {
        // Replace common HTML entities returned by Open Trivia DB with plain characters.
        return text
                .replace("&quot;", "\"")
                .replace("&#039;", "'")
                .replace("&apos;", "'")
                .replace("&amp;", "&")
                .replace("&lt;", "<")
                .replace("&gt;", ">")
                .replace("&ldquo;", "“")
                .replace("&rdquo;", "”")
                .replace("&lsquo;", "‘")
                .replace("&rsquo;", "’")
                .replace("&ndash;", "–")
                .replace("&mdash;", "—");
    }

    // --- Gameplay & Scoring Methods ---

    public static List<String> prepareChoices(TriviaQuestion question) {
        // Copy incorrect answers into a new list so the original question stays unchanged.
        List<String> choices = new ArrayList<>(question.incorrectAnswers);
        choices.add(question.correctAnswer);

        // Randomize choice order so the correct answer isn't predictable.
        Collections.shuffle(choices);
        return choices;
    }

    public static int pointsForDifficulty(String difficulty) {
        // Higher difficulty levels reward more points per correct answer.
        return switch (difficulty.toLowerCase()) {
            case "easy" -> 10;
            case "medium" -> 20;
            case "hard" -> 30;
            default -> 10;
        };
    }

    public static void printFinalSummary(int score, int correctCount, int totalQuestions) {
        System.out.println("\n=== Final Summary ===");
        System.out.println("Score: " + score + " points");
        System.out.println("Correct Answers: " + correctCount + " / " + totalQuestions);

        // Compute accuracy ratio to assign an end-of-round rank message.
        double ratio = totalQuestions > 0 ? (double) correctCount / totalQuestions : 0.0;
        if (ratio == 1.0) {
            System.out.println("Result: Olympian Champion — every myth answered right!");
        } else if (ratio >= 0.6) {
            System.out.println("Result: Mythic Scholar — solid knowledge across the realms.");
        } else {
            System.out.println("Result: Mortal Adventurer — give another round a shot!");
        }
    }
}