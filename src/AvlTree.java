import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.Set;

public class AvlTree {
    private static final int ARRAY_SIZE = 10_000;
    private static final int SEARCH_COUNT = 100;
    private static final int DELETE_COUNT = 1_000;
    private static final long SEED = 20260513L;

    public static void main(String[] args) throws IOException {
        Locale.setDefault(Locale.US);

        Path outputDir = args.length > 0 ? Paths.get(args[0]) : Paths.get("results");
        Files.createDirectories(outputDir);

        int[] values = generateUniqueRandomArray(ARRAY_SIZE, SEED);
        writeArray(outputDir.resolve("random_array.csv"), values);

        AVLTree tree = new AVLTree();
        List<RunRow> insertRows = new ArrayList<>();
        List<RunRow> searchRows = new ArrayList<>();
        List<RunRow> deleteRows = new ArrayList<>();
        List<RunRow> allRows = new ArrayList<>();

        for (int i = 0; i < values.length; i++) {
            OperationResult result = tree.insert(values[i]);
            RunRow row = RunRow.from("insert", i + 1, values[i], result, tree.size(), tree.height());
            insertRows.add(row);
            allRows.add(row);
        }

        int[] searchIndexes = chooseRandomIndexes(ARRAY_SIZE, SEARCH_COUNT, SEED + 1);
        for (int i = 0; i < searchIndexes.length; i++) {
            int value = values[searchIndexes[i]];
            OperationResult result = tree.search(value);
            RunRow row = RunRow.from("search", i + 1, value, result, tree.size(), tree.height());
            searchRows.add(row);
            allRows.add(row);
        }
        writeSelected(outputDir.resolve("search_selected_values.csv"), values, searchIndexes);

        int[] deleteIndexes = chooseRandomIndexes(ARRAY_SIZE, DELETE_COUNT, SEED + 2);
        for (int i = 0; i < deleteIndexes.length; i++) {
            int value = values[deleteIndexes[i]];
            OperationResult result = tree.delete(value);
            RunRow row = RunRow.from("delete", i + 1, value, result, tree.size(), tree.height());
            deleteRows.add(row);
            allRows.add(row);
        }
        writeSelected(outputDir.resolve("delete_selected_values.csv"), values, deleteIndexes);

        writeRows(outputDir.resolve("insert_results.csv"), insertRows);
        writeRows(outputDir.resolve("search_results.csv"), searchRows);
        writeRows(outputDir.resolve("delete_results.csv"), deleteRows);
        writeRows(outputDir.resolve("all_results.csv"), allRows);
        writeSummary(outputDir.resolve("summary.txt"), insertRows, searchRows, deleteRows, tree);

        System.out.println("Experiment completed.");
        System.out.println("Output directory: " + outputDir.toAbsolutePath());
        System.out.println(summaryLine("insert", insertRows));
        System.out.println(summaryLine("search", searchRows));
        System.out.println(summaryLine("delete", deleteRows));
    }

    private static int[] generateUniqueRandomArray(int size, long seed) {
        Random random = new Random(seed);
        Set<Integer> set = new LinkedHashSet<>();
        while (set.size() < size) {
            set.add(random.nextInt(1_000_000));
        }
        int[] result = new int[size];
        int i = 0;
        for (int value : set) {
            result[i++] = value;
        }
        return result;
    }

    private static int[] chooseRandomIndexes(int arraySize, int count, long seed) {
        List<Integer> indexes = new ArrayList<>(arraySize);
        for (int i = 0; i < arraySize; i++) {
            indexes.add(i);
        }
        Collections.shuffle(indexes, new Random(seed));
        int[] selected = new int[count];
        for (int i = 0; i < count; i++) {
            selected[i] = indexes.get(i);
        }
        return selected;
    }

    private static void writeArray(Path path, int[] values) throws IOException {
        try (BufferedWriter writer = Files.newBufferedWriter(path, StandardCharsets.UTF_8)) {
            writer.write("index,value");
            writer.newLine();
            for (int i = 0; i < values.length; i++) {
                writer.write((i + 1) + "," + values[i]);
                writer.newLine();
            }
        }
    }

    private static void writeSelected(Path path, int[] values, int[] indexes) throws IOException {
        try (BufferedWriter writer = Files.newBufferedWriter(path, StandardCharsets.UTF_8)) {
            writer.write("selection_index,array_index,value");
            writer.newLine();
            for (int i = 0; i < indexes.length; i++) {
                int arrayIndex = indexes[i];
                writer.write((i + 1) + "," + (arrayIndex + 1) + "," + values[arrayIndex]);
                writer.newLine();
            }
        }
    }

    private static void writeRows(Path path, List<RunRow> rows) throws IOException {
        try (BufferedWriter writer = Files.newBufferedWriter(path, StandardCharsets.UTF_8)) {
            writer.write(RunRow.header());
            writer.newLine();
            for (RunRow row : rows) {
                writer.write(row.toCsv());
                writer.newLine();
            }
        }
    }

    private static void writeSummary(Path path, List<RunRow> insertRows, List<RunRow> searchRows,
                                     List<RunRow> deleteRows, AVLTree tree) throws IOException {
        try (BufferedWriter writer = Files.newBufferedWriter(path, StandardCharsets.UTF_8)) {
            writer.write("AVL tree experiment summary");
            writer.newLine();
            writer.write("Seed: " + SEED);
            writer.newLine();
            writer.write("Initial generated values: " + ARRAY_SIZE);
            writer.newLine();
            writer.write("Search operations: " + SEARCH_COUNT);
            writer.newLine();
            writer.write("Delete operations: " + DELETE_COUNT);
            writer.newLine();
            writer.write("Final size: " + tree.size());
            writer.newLine();
            writer.write("Final tree height: " + tree.height());
            writer.newLine();
            writer.newLine();
            writer.write(summaryLine("insert", insertRows));
            writer.newLine();
            writer.write(summaryLine("search", searchRows));
            writer.newLine();
            writer.write(summaryLine("delete", deleteRows));
            writer.newLine();
        }
    }

    private static String summaryLine(String operation, List<RunRow> rows) {
        return String.format(Locale.US,
                "%s: count=%d, avg_time_ns=%.2f, avg_operations=%.2f, avg_rotations=%.4f, success=%d",
                operation, rows.size(), averageTime(rows), averageOperations(rows), averageRotations(rows), successCount(rows));
    }

    private static double averageTime(List<RunRow> rows) {
        return rows.stream().mapToLong(row -> row.timeNanos).average().orElse(0.0);
    }

    private static double averageOperations(List<RunRow> rows) {
        return rows.stream().mapToLong(row -> row.operations).average().orElse(0.0);
    }

    private static double averageRotations(List<RunRow> rows) {
        return rows.stream().mapToInt(row -> row.rotations).average().orElse(0.0);
    }

    private static long successCount(List<RunRow> rows) {
        return rows.stream().filter(row -> row.success).count();
    }

    private static final class RunRow {
        final String type;
        final int index;
        final int value;
        final long timeNanos;
        final long operations;
        final int rotations;
        final boolean success;
        final int sizeAfter;
        final int heightAfter;

        private RunRow(String type, int index, int value, long timeNanos, long operations,
                       int rotations, boolean success, int sizeAfter, int heightAfter) {
            this.type = type;
            this.index = index;
            this.value = value;
            this.timeNanos = timeNanos;
            this.operations = operations;
            this.rotations = rotations;
            this.success = success;
            this.sizeAfter = sizeAfter;
            this.heightAfter = heightAfter;
        }

        static RunRow from(String type, int index, int value, OperationResult result, int sizeAfter, int heightAfter) {
            return new RunRow(type, index, value, result.timeNanos, result.operations,
                    result.rotations, result.success, sizeAfter, heightAfter);
        }

        static String header() {
            return "type,index,value,time_nanos,operations,rotations,success,size_after,height_after";
        }

        String toCsv() {
            return type + "," + index + "," + value + "," + timeNanos + "," + operations + "," +
                    rotations + "," + success + "," + sizeAfter + "," + heightAfter;
        }
    }

    private static final class OperationResult {
        final long timeNanos;
        final long operations;
        final int rotations;
        final boolean success;

        OperationResult(long timeNanos, long operations, int rotations, boolean success) {
            this.timeNanos = timeNanos;
            this.operations = operations;
            this.rotations = rotations;
            this.success = success;
        }
    }

    private static final class Counter {
        long operations;
        int rotations;

        void op() {
            operations++;
        }

        void ops(long count) {
            operations += count;
        }
    }

    private static final class AVLTree {
        private Node root;
        private int size;

        OperationResult insert(int key) {
            Counter counter = new Counter();
            int oldSize = size;
            long start = System.nanoTime();
            root = insert(root, key, counter);
            long end = System.nanoTime();
            return new OperationResult(end - start, counter.operations, counter.rotations, size > oldSize);
        }

        OperationResult search(int key) {
            Counter counter = new Counter();
            long start = System.nanoTime();
            boolean found = search(root, key, counter);
            long end = System.nanoTime();
            return new OperationResult(end - start, counter.operations, counter.rotations, found);
        }

        OperationResult delete(int key) {
            Counter counter = new Counter();
            boolean[] removed = new boolean[]{false};
            long start = System.nanoTime();
            root = delete(root, key, counter, removed);
            if (removed[0]) {
                size--;
            }
            long end = System.nanoTime();
            return new OperationResult(end - start, counter.operations, counter.rotations, removed[0]);
        }

        int size() {
            return size;
        }

        int height() {
            return height(root);
        }

        private Node insert(Node node, int key, Counter counter) {
            counter.op();
            if (node == null) {
                counter.ops(2);
                size++;
                return new Node(key);
            }

            counter.op();
            if (key < node.key) {
                node.left = insert(node.left, key, counter);
            } else {
                counter.op();
                if (key > node.key) {
                    node.right = insert(node.right, key, counter);
                } else {
                    return node;
                }
            }

            updateHeight(node, counter);
            return rebalance(node, counter);
        }

        private boolean search(Node node, int key, Counter counter) {
            Node current = node;
            while (current != null) {
                counter.op();
                counter.op();
                if (key == current.key) {
                    return true;
                }
                counter.op();
                if (key < current.key) {
                    current = current.left;
                } else {
                    current = current.right;
                }
            }
            counter.op();
            return false;
        }

        private Node delete(Node node, int key, Counter counter, boolean[] removed) {
            counter.op();
            if (node == null) {
                return null;
            }

            counter.op();
            if (key < node.key) {
                node.left = delete(node.left, key, counter, removed);
            } else {
                counter.op();
                if (key > node.key) {
                    node.right = delete(node.right, key, counter, removed);
                } else {
                    if (node.left == null || node.right == null) {
                        counter.ops(3);
                        removed[0] = true;
                        return node.left != null ? node.left : node.right;
                    }

                    Node successor = minValueNode(node.right, counter);
                    counter.op();
                    node.key = successor.key;
                    node.right = delete(node.right, successor.key, counter, removed);
                }
            }

            updateHeight(node, counter);
            return rebalance(node, counter);
        }

        private Node minValueNode(Node node, Counter counter) {
            Node current = node;
            while (current.left != null) {
                counter.op();
                current = current.left;
            }
            counter.op();
            return current;
        }

        private Node rebalance(Node node, Counter counter) {
            int balance = balanceFactor(node, counter);
            counter.op();
            if (balance > 1) {
                counter.op();
                if (balanceFactor(node.left, counter) < 0) {
                    node.left = rotateLeft(node.left, counter);
                }
                return rotateRight(node, counter);
            }

            counter.op();
            if (balance < -1) {
                counter.op();
                if (balanceFactor(node.right, counter) > 0) {
                    node.right = rotateRight(node.right, counter);
                }
                return rotateLeft(node, counter);
            }

            return node;
        }

        private Node rotateRight(Node y, Counter counter) {
            counter.rotations++;
            counter.ops(5);
            Node x = y.left;
            Node t2 = x.right;
            x.right = y;
            y.left = t2;
            updateHeight(y, counter);
            updateHeight(x, counter);
            return x;
        }

        private Node rotateLeft(Node x, Counter counter) {
            counter.rotations++;
            counter.ops(5);
            Node y = x.right;
            Node t2 = y.left;
            y.left = x;
            x.right = t2;
            updateHeight(x, counter);
            updateHeight(y, counter);
            return y;
        }

        private int balanceFactor(Node node, Counter counter) {
            counter.op();
            if (node == null) {
                return 0;
            }
            return height(node.left, counter) - height(node.right, counter);
        }

        private void updateHeight(Node node, Counter counter) {
            counter.op();
            node.height = Math.max(height(node.left, counter), height(node.right, counter)) + 1;
        }

        private int height(Node node, Counter counter) {
            counter.op();
            return node == null ? 0 : node.height;
        }

        private int height(Node node) {
            return node == null ? 0 : node.height;
        }
    }

    private static final class Node {
        int key;
        int height;
        Node left;
        Node right;

        Node(int key) {
            this.key = key;
            this.height = 1;
        }
    }
}
