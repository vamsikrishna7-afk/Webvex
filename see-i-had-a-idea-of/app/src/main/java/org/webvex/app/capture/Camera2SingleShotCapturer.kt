package org.webvex.app.capture

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.ImageFormat
import android.hardware.camera2.CameraCaptureSession
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraDevice
import android.hardware.camera2.CameraManager
import android.hardware.camera2.CaptureRequest
import android.media.ImageReader
import android.os.Handler
import android.os.HandlerThread
import android.util.Size
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import org.webvex.app.capability.PermissionGate
import org.webvex.app.security.RedactingLogger
import kotlin.coroutines.resume

/**
 * API 23+ single-frame JPEG capturer using Camera2.
 * Returns null gracefully if permission is missing, hardware is unavailable, or the OS restricts background camera access.
 */
class Camera2SingleShotCapturer(private val context: Context) {

    suspend fun captureSingleJpeg(lensFacing: Int): ByteArray? {
        if (!PermissionGate.hasCameraPermission(context)) return null
        return withTimeoutOrNull(CAPTURE_TIMEOUT_MS) {
            captureInternal(lensFacing)
        }
    }

    @SuppressLint("MissingPermission")
    private suspend fun captureInternal(lensFacing: Int): ByteArray? =
        suspendCancellableCoroutine { cont ->
            val manager = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
            if (manager == null) {
                cont.resume(null)
                return@suspendCancellableCoroutine
            }

            val cameraId = findCameraId(manager, lensFacing)
            if (cameraId == null) {
                cont.resume(null)
                return@suspendCancellableCoroutine
            }

            val targetSize = selectJpegSize(manager, cameraId)
            val thread = HandlerThread("WebvexCam-$lensFacing").apply { start() }
            val handler = Handler(thread.looper)
            val reader = ImageReader.newInstance(
                targetSize.width,
                targetSize.height,
                ImageFormat.JPEG,
                1
            )

            var cameraDevice: CameraDevice? = null
            var captureSession: CameraCaptureSession? = null
            var completed = false

            fun finishWith(bytes: ByteArray?) {
                if (completed) return
                completed = true
                try {
                    captureSession?.close()
                } catch (_: Exception) {
                }
                try {
                    cameraDevice?.close()
                } catch (_: Exception) {
                }
                try {
                    reader.close()
                } catch (_: Exception) {
                }
                thread.quitSafely()
                if (cont.isActive) {
                    cont.resume(bytes)
                }
            }

            cont.invokeOnCancellation {
                finishWith(null)
            }

            reader.setOnImageAvailableListener({ imageReader ->
                val image = try {
                    imageReader.acquireLatestImage()
                } catch (_: Exception) {
                    null
                }
                if (image == null) {
                    finishWith(null)
                    return@setOnImageAvailableListener
                }
                val bytes = try {
                    val buffer = image.planes[0].buffer
                    ByteArray(buffer.remaining()).also { buffer.get(it) }
                } catch (_: Exception) {
                    null
                } finally {
                    image.close()
                }
                finishWith(bytes)
            }, handler)

            try {
                manager.openCamera(
                    cameraId,
                    object : CameraDevice.StateCallback() {
                        override fun onOpened(camera: CameraDevice) {
                            cameraDevice = camera
                            try {
                                val surface = reader.surface
                                @Suppress("DEPRECATION")
                                camera.createCaptureSession(
                                    listOf(surface),
                                    object : CameraCaptureSession.StateCallback() {
                                        override fun onConfigured(session: CameraCaptureSession) {
                                            captureSession = session
                                            try {
                                                val builder = camera.createCaptureRequest(
                                                    CameraDevice.TEMPLATE_STILL_CAPTURE
                                                ).apply {
                                                    addTarget(surface)
                                                    set(
                                                        CaptureRequest.CONTROL_AF_MODE,
                                                        CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_PICTURE
                                                    )
                                                }
                                                session.capture(builder.build(), null, handler)
                                            } catch (ex: Exception) {
                                                RedactingLogger.w(
                                                    "Camera2Capturer",
                                                    "Capture request failed: ${ex.javaClass.simpleName}"
                                                )
                                                finishWith(null)
                                            }
                                        }

                                        override fun onConfigureFailed(session: CameraCaptureSession) {
                                            finishWith(null)
                                        }
                                    },
                                    handler
                                )
                            } catch (ex: Exception) {
                                RedactingLogger.w(
                                    "Camera2Capturer",
                                    "Session setup failed: ${ex.javaClass.simpleName}"
                                )
                                finishWith(null)
                            }
                        }

                        override fun onDisconnected(camera: CameraDevice) {
                            camera.close()
                            finishWith(null)
                        }

                        override fun onError(camera: CameraDevice, error: Int) {
                            RedactingLogger.w("Camera2Capturer", "Camera device error code: $error")
                            camera.close()
                            finishWith(null)
                        }
                    },
                    handler
                )
            } catch (ex: Exception) {
                RedactingLogger.w("Camera2Capturer", "openCamera blocked/failed: ${ex.javaClass.simpleName}")
                finishWith(null)
            }
        }

    private fun findCameraId(manager: CameraManager, lensFacing: Int): String? {
        return try {
            manager.cameraIdList.firstOrNull { id ->
                manager.getCameraCharacteristics(id)
                    .get(CameraCharacteristics.LENS_FACING) == lensFacing
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun selectJpegSize(manager: CameraManager, cameraId: String): Size {
        return try {
            val map = manager.getCameraCharacteristics(cameraId)
                .get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP)
            val sizes = map?.getOutputSizes(ImageFormat.JPEG).orEmpty()
            sizes
                .filter { it.width <= 1280 && it.height <= 960 }
                .maxByOrNull { it.width * it.height }
                ?: sizes.minByOrNull { it.width * it.height }
                ?: Size(640, 480)
        } catch (_: Exception) {
            Size(640, 480)
        }
    }

    companion object {
        private const val CAPTURE_TIMEOUT_MS = 4_500L
    }
}
