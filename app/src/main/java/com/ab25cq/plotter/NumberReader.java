package com.ab25cq.plotter;

import com.google.android.gms.tasks.Tasks;
import com.google.mlkit.vision.common.InputImage;
import com.google.mlkit.vision.text.TextRecognition;
import com.google.mlkit.vision.text.TextRecognizer;
import com.google.mlkit.vision.text.latin.TextRecognizerOptions;

import java.util.Arrays;
import java.util.List;
import java.util.concurrent.ExecutionException;

/** Runs the bundled ML Kit recognizer on the grayscale camera guide. */
final class NumberReader implements AutoCloseable {
    private final TextRecognizer recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS);

    String read(byte[] luma, int width, int height, boolean includeText)
            throws ExecutionException, InterruptedException {
        // NV21 uses two-by-two chroma samples. Supply neutral chroma for the grayscale crop.
        int evenWidth = width & ~1;
        int evenHeight = height & ~1;
        if (evenWidth < 2 || evenHeight < 2) {
            return null;
        }
        int pixels = evenWidth * evenHeight;
        byte[] nv21 = new byte[pixels + pixels / 2];
        for (int row = 0; row < evenHeight; row++) {
            System.arraycopy(luma, row * width, nv21, row * evenWidth, evenWidth);
        }
        Arrays.fill(nv21, pixels, nv21.length, (byte) 128);

        List<String> values = recognize(nv21, evenWidth, evenHeight, includeText);
        if (values.isEmpty()) {
            // Retry with reversed polarity for illuminated digits on dark displays.
            for (int i = 0; i < pixels; i++) {
                nv21[i] = (byte) (255 - (nv21[i] & 255));
            }
            values = recognize(nv21, evenWidth, evenHeight, includeText);
        }
        return values.size() == 1 ? values.get(0) : null;
    }

    private List<String> recognize(byte[] nv21, int width, int height, boolean includeText)
            throws ExecutionException, InterruptedException {
        InputImage image = InputImage.fromByteArray(nv21, width, height, 0, InputImage.IMAGE_FORMAT_NV21);
        String text = Tasks.await(recognizer.process(image)).getText();
        if (includeText) {
            return text.trim().isEmpty() ? java.util.Collections.emptyList() : java.util.Collections.singletonList(text);
        }
        return NumberText.findValues(text);
    }

    @Override
    public void close() {
        recognizer.close();
    }
}
