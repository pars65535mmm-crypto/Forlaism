package com.tyami.forlaism.aaitoka.runtime;

import com.tyami.forlaism.aaitoka.graph.MethodNode;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * 実行中のスレッドからStackTraceを取得・解析するクラス。
 *
 * 静的なCallGraphとは独立して動作する。
 * 実際に実行されているメソッドの呼び出し階層を記録する。
 */
public final class StackTraceAnalyzer {

    private static final int DEFAULT_MAX_FRAMES = 128;
    private static final int MAX_FRAMES = 4096;

    private static final StackWalker STACK_WALKER =
            StackWalker.getInstance();

    private StackTraceAnalyzer() {
    }

    /**
     * デフォルト設定でStackTraceを取得する。
     */
    public static TraceSnapshot capture() {
        return capture(DEFAULT_MAX_FRAMES);
    }

    /**
     * 指定された最大フレーム数でStackTraceを取得する。
     *
     * @param maxFrames 最大取得フレーム数
     */
    public static TraceSnapshot capture(int maxFrames) {

        if (maxFrames <= 0 || maxFrames > MAX_FRAMES) {
            throw new IllegalArgumentException(
                    "maxFrames must be between 1 and " + MAX_FRAMES
            );
        }

        Thread thread = Thread.currentThread();

        List<TraceFrame> frames = STACK_WALKER.walk(stream ->
                stream
                        // StackTraceAnalyzer自身のフレームを除外
                        .filter(frame ->
                                !frame.getClassName().equals(
                                        StackTraceAnalyzer.class.getName()
                                )
                        )

                        .limit(maxFrames)

                        .map(StackTraceAnalyzer::convertFrame)

                        .collect(Collectors.toCollection(ArrayList::new))
        );

        return new TraceSnapshot(
                Instant.now(),
                thread.getId(),
                thread.getName(),
                frames
        );
    }

    /**
     * StackWalkerのフレームを独自形式に変換する。
     */
    private static TraceFrame convertFrame(
            StackWalker.StackFrame frame
    ) {

        return new TraceFrame(
                frame.getClassName(),
                frame.getMethodName(),
                frame.getDescriptor(),
                frame.getFileName(),
                frame.getLineNumber(),
                frame.getByteCodeIndex(),
                frame.isNativeMethod()
        );
    }

    /**
     * StackTrace上の1フレーム。
     *
     * MethodNodeとは別のデータ構造にすることで、
     * 実行時情報と静的解析情報を混同しないようにする。
     */
    public record TraceFrame(
            String className,
            String methodName,
            String descriptor,
            String fileName,
            int lineNumber,
            int byteCodeIndex,
            boolean nativeMethod
    ) {

        public TraceFrame {
            Objects.requireNonNull(className);
            Objects.requireNonNull(methodName);
            Objects.requireNonNull(descriptor);
        }

        /**
         * 静的解析用のMethodNodeに変換する。
         *
         * Descriptorが取得できているため、
         * CallGraph上のメソッドと照合できる。
         */
        public MethodNode toMethodNode() {

            return new MethodNode(
                    className.replace('.', '/'),
                    methodName,
                    descriptor
            );
        }

        /**
         * メソッドの識別文字列を返す。
         */
        public String getMethodId() {

            return className
                    + "#"
                    + methodName
                    + descriptor;
        }
    }

    /**
     * StackTrace全体の取得結果。
     */
    public record TraceSnapshot(
            Instant timestamp,
            long threadId,
            String threadName,
            List<TraceFrame> frames
    ) {

        public TraceSnapshot {
            Objects.requireNonNull(timestamp);
            Objects.requireNonNull(threadName);
            frames = List.copyOf(frames);
        }

        /**
         * 取得したフレーム数。
         */
        public int size() {
            return frames.size();
        }

        /**
         * フレームが存在するか。
         */
        public boolean isEmpty() {
            return frames.isEmpty();
        }

        /**
         * 最上位のフレームを取得する。
         *
         * StackTraceの先頭は、この解析を呼び出した側。
         */
        public TraceFrame getTopFrame() {

            if (frames.isEmpty()) {
                return null;
            }

            return frames.get(0);
        }

        /**
         * 最下位のフレームを取得する。
         */
        public TraceFrame getBottomFrame() {

            if (frames.isEmpty()) {
                return null;
            }

            return frames.get(frames.size() - 1);
        }

        /**
         * StackTraceを読みやすい文字列に変換する。
         */
        public String format() {

            StringBuilder builder = new StringBuilder();

            builder.append("Thread: ")
                    .append(threadName)
                    .append(" (")
                    .append(threadId)
                    .append(")\n");

            builder.append("Timestamp: ")
                    .append(timestamp)
                    .append("\n");

            builder.append("Frames: ")
                    .append(frames.size())
                    .append("\n");

            for (int i = 0; i < frames.size(); i++) {

                TraceFrame frame = frames.get(i);

                builder.append("  [")
                        .append(i)
                        .append("] ")
                        .append(frame.getMethodId());

                if (frame.fileName() != null) {
                    builder.append(" (")
                            .append(frame.fileName())
                            .append(":")
                            .append(frame.lineNumber())
                            .append(")");
                }

                builder.append("\n");
            }

            return builder.toString();
        }

        /**
         * StackTraceから観測された呼び出し関係を生成する。
         *
         * StackTraceは上から下に並んでいるため、
         * 下位フレームから上位フレームへの方向が
         * 呼び出し元 -> 呼び出し先になる。
         */
        public List<ObservedCall> getObservedCalls() {

            List<ObservedCall> calls = new ArrayList<>();

            for (int i = frames.size() - 1; i > 0; i--) {

                TraceFrame caller = frames.get(i);
                TraceFrame callee = frames.get(i - 1);

                calls.add(new ObservedCall(
                        caller.toMethodNode(),
                        callee.toMethodNode()
                ));
            }

            return List.copyOf(calls);
        }
    }

    /**
     * 実行時に観測されたメソッド呼び出し。
     *
     * 静的なMethodReferenceとは区別する。
     */
    public record ObservedCall(
            MethodNode caller,
            MethodNode callee
    ) {

        public ObservedCall {
            Objects.requireNonNull(caller);
            Objects.requireNonNull(callee);
        }
    }
}