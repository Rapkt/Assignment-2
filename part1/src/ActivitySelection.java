import java.util.Arrays;
import java.util.Comparator;
import java.nio.file.*;
import java.io.*;
public class ActivitySelection {
    static class data {
        int start;
        int finish;
        int weight;

        data(int start, int finish, int weight) {
            this.start = start;
            this.finish = finish;
            this.weight = weight;
        }
    }

    public static long solver(data[] input, int size) {
        long[] dp = new long[size + 1];
        Arrays.fill(dp, -1);

        return solverAux(input, 0, dp, size);
    }

    public static int binarySearch(data[] input, int size, int left, int finish) {
        int right = size - 1, res = size, mid;
        while (right >= left) {
            mid = left + (right - left) / 2;
            if (input[mid].start >= finish) {
                right = mid - 1;
                res = mid;
            } else {
                left = mid + 1;
            }
        }
        return res;
    }

    public static long solverAux(data[] input, int i, long[] dp, int size) {
        if (i >= size) return 0;
        if (dp[i] != -1) return dp[i];

        // case 1
        long temp1 = input[i].weight + solverAux(input, binarySearch(input, size, i + 1, input[i].finish), dp, size);
        //case 2
        long temp2 = solverAux(input, i + 1, dp, size);

        dp[i] = Math.max(temp1, temp2);
        return dp[i];
    }

    public static void main(String[] args) throws IOException {
        Path path = Paths.get(args[0]);
        data[] Input = null;
        try (BufferedReader reader = Files.newBufferedReader(path)) {
            int n = Integer.parseInt(reader.readLine().trim());
            Input = new data[n];
            for (int i = 0; i < n; i++) {
                String[] temp = reader.readLine().trim().split("\\s+");
                Input[i] = new data(Integer.parseInt(temp[0]), Integer.parseInt(temp[1]), Integer.parseInt(temp[2]));
            }
        } catch (IOException e) {
            System.err.println("Error reading file: " + e.getMessage());
            return;
        }
        if (Input != null) {
            Arrays.sort(Input, Comparator.comparingInt(item -> item.start));
            long res = solver(Input, Input.length);
            String fileName = path.getFileName().toString();
            int idx = fileName.lastIndexOf('.');
            if (idx > 0) {
                fileName = fileName.substring(0, idx);
            }
            fileName = fileName.concat("_23011929.out");
            Path parent = path.getParent();
            Path output;
            if (parent != null) {
                output = parent.resolve(fileName);
            } else {
                output = Paths.get(fileName);
            }
            Files.writeString(output, String.valueOf(res));
        }

    }
}