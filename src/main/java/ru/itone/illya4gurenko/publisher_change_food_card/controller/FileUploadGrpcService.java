package ru.itone.illya4gurenko.publisher_change_food_card.controller;

import io.grpc.stub.StreamObserver;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.devh.boot.grpc.server.service.GrpcService;
import ru.itone.illya4gurenko.grpc.FileChunk;
import ru.itone.illya4gurenko.grpc.FileUploadServiceGrpc;
import ru.itone.illya4gurenko.grpc.UploadStatus;
import ru.itone.illya4gurenko.publisher_change_food_card.config.ConstantsUtils;
import ru.itone.illya4gurenko.publisher_change_food_card.metrics.PublisherMetrics;
import ru.itone.illya4gurenko.publisher_change_food_card.service.GenerateDirService;
import ru.itone.illya4gurenko.publisher_change_food_card.service.ProcessFileService;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * gRPC-сервис для потокового приёма файлов частями и запуска их обработки.
 */
@Slf4j
@GrpcService
@RequiredArgsConstructor
public class FileUploadGrpcService extends FileUploadServiceGrpc.FileUploadServiceImplBase {

    private final ProcessFileService processFileService;
    private final GenerateDirService generateDirService;

    /**
     * Реализует RPC-метод потокового приёма файла по gRPC.
     * Записывает входящие чанки на диск и по завершении потока запускает обработку файла.
     */
    @Override
    public StreamObserver<FileChunk> uploadFile(StreamObserver<UploadStatus> responseObserver) {
        return new StreamObserver<FileChunk>() {

            private String filename;
            private Path inProgressPath;
            private OutputStream outputStream;
            private long totalBytesReceived = 0;

            /**
             * Принимает очередной чанк файла и дописывает его в файл рабочего каталога.
             */
            @Override
            public void onNext(FileChunk fileChunk) {
                try {
                    if (outputStream == null) {
                        filename = fileChunk.getFileName();
                        log.info("Started receiving gRPC file stream: filename={}", filename);

                        Path todayDir = generateDirService.createDir();
                        inProgressPath = todayDir.resolve(ConstantsUtils.DIR_IN_PROGRESS)
                                .resolve(filename + ConstantsUtils.POINT_IN_PROGRESS);
                        outputStream = Files.newOutputStream(inProgressPath);
                    }

                    byte[] bytes = fileChunk.getContent().toByteArray();
                    outputStream.write(bytes);
                    totalBytesReceived += bytes.length;

                } catch (IOException e) {
                    log.error("Failed to write gRPC file chunk: filename={}", filename, e);
                    onError(e);
                }
            }

            /**
             * Обрабатывает ошибку gRPC-потока, закрывает выходной поток и возвращает клиенту неуспешный статус.
             */
            @Override
            public void onError(Throwable t) {
                log.error("gRPC upload stream failed: filename={}", filename, t);
                closeStreamQuietly();

                UploadStatus status = UploadStatus.newBuilder()
                        .setIsSuccess(false)
                        .setMessage("Upload failed: " + t.getMessage())
                        .setBytesReceived(totalBytesReceived)
                        .build();

                responseObserver.onNext(status);
                responseObserver.onCompleted();
            }

            /**
             * Завершает приём gRPC-потока, запускает обработку собранного файла и отправляет итоговый статус клиенту.
             */
            @Override
            public void onCompleted() {
                log.info("Finished receiving gRPC file stream: filename={}, bytesReceived={}", filename, totalBytesReceived);
                closeStreamQuietly();

                try {
                    processFileService.process(inProgressPath, PublisherMetrics.CHANNEL_GRPC);

                    UploadStatus status = UploadStatus.newBuilder()
                            .setIsSuccess(true)
                            .setMessage("file processed successfully")
                            .setBytesReceived(totalBytesReceived)
                            .build();

                    responseObserver.onNext(status);
                    responseObserver.onCompleted();

                } catch (Exception e) {
                    log.error("Failed to process gRPC uploaded file: filename={}", filename, e);

                    UploadStatus status = UploadStatus.newBuilder()
                            .setIsSuccess(false)
                            .setMessage("processing error: " + e.getMessage())
                            .setBytesReceived(totalBytesReceived)
                            .build();

                    responseObserver.onNext(status);
                    responseObserver.onCompleted();
                }
            }

            /**
             * Сбрасывает буфер и безопасно закрывает поток записи файла.
             */
            private void closeStreamQuietly() {
                if (outputStream != null) {
                    try {
                        outputStream.flush();
                        outputStream.close();
                    } catch (Exception e) {
                        log.error("Failed to close output stream: filename={}", filename, e);
                    }
                }
            }
        };
    }
}
