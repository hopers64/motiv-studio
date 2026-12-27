package ru.motiv.studio.domain

import android.graphics.Bitmap
import android.graphics.PointF
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.face.Face
import com.google.mlkit.vision.face.FaceContour
import com.google.mlkit.vision.face.FaceDetection
import com.google.mlkit.vision.face.FaceDetectorOptions
import com.google.mlkit.vision.face.FaceLandmark
import java.util.concurrent.TimeUnit

/** A point normalised to the original photo (0..1 on both axes). */
data class NormPoint(val x: Float, val y: Float)

/**
 * Lightweight face description derived on-device by ML Kit. Only geometry is
 * kept in memory; the photo and the detected mesh never leave the phone.
 */
data class FaceGeometry(
    val faceOval: List<NormPoint> = emptyList(),
    val leftEye: List<NormPoint> = emptyList(),
    val rightEye: List<NormPoint> = emptyList(),
    val leftBrowTop: List<NormPoint> = emptyList(),
    val rightBrowTop: List<NormPoint> = emptyList(),
    val leftBrowBottom: List<NormPoint> = emptyList(),
    val rightBrowBottom: List<NormPoint> = emptyList(),
    val upperLipTop: List<NormPoint> = emptyList(),
    val upperLipBottom: List<NormPoint> = emptyList(),
    val lowerLipTop: List<NormPoint> = emptyList(),
    val lowerLipBottom: List<NormPoint> = emptyList(),
    val noseBridge: List<NormPoint> = emptyList(),
    val noseBottom: List<NormPoint> = emptyList(),
    val leftCheek: List<NormPoint> = emptyList(),
    val rightCheek: List<NormPoint> = emptyList(),
    val leftEyeCenter: NormPoint = NormPoint(0.4f, 0.4f),
    val rightEyeCenter: NormPoint = NormPoint(0.6f, 0.4f),
    val leftBrowCenter: NormPoint = NormPoint(0.4f, 0.34f),
    val rightBrowCenter: NormPoint = NormPoint(0.6f, 0.34f),
    val mouthLeft: NormPoint = NormPoint(0.45f, 0.66f),
    val mouthRight: NormPoint = NormPoint(0.55f, 0.66f),
    val mouthBottom: NormPoint = NormPoint(0.5f, 0.69f),
    val noseBase: NormPoint = NormPoint(0.5f, 0.58f)
) {
    val isValid: Boolean get() = faceOval.size >= 8 && (leftEye.isNotEmpty() || rightEye.isNotEmpty()) && upperLipTop.isNotEmpty()
}

object FaceAnalyzer {
    private val detector by lazy {
        FaceDetection.getClient(
            FaceDetectorOptions.Builder()
                .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_ACCURATE)
                .setLandmarkMode(FaceDetectorOptions.LANDMARK_MODE_ALL)
                .setContourMode(FaceDetectorOptions.CONTOUR_MODE_ALL)
                .setMinFaceSize(0.14f)
                .build()
        )
    }

    /**
     * Runs on a background thread. Returns null for photos without a clearly
     * visible face; callers show a friendly explanation and keep effects usable.
     */
    fun detect(bitmap: Bitmap): FaceGeometry? {
        return runCatching {
            val image = InputImage.fromBitmap(bitmap, 0)
            val faces = Tasks.await(detector.process(image), 25, TimeUnit.SECONDS)
            val face = faces.maxByOrNull { it.boundingBox.width() * it.boundingBox.height() } ?: return null
            val w = bitmap.width.toFloat()
            val h = bitmap.height.toFloat()
            fun contour(type: Int): List<NormPoint> =
                face.getContour(type)?.points?.map { NormPoint(it.x / w, it.y / h) } ?: emptyList()
            fun landmark(type: Int): NormPoint? = face.getLandmark(type)?.position?.let { NormPoint(it.x / w, it.y / h) }
            fun mean(points: List<NormPoint>, fallback: NormPoint): NormPoint =
                if (points.isEmpty()) fallback else NormPoint(points.map { it.x }.average().toFloat(), points.map { it.y }.average().toFloat())

            val leftEye = contour(FaceContour.LEFT_EYE)
            val rightEye = contour(FaceContour.RIGHT_EYE)
            val leftBrow = contour(FaceContour.LEFT_EYEBROW_TOP)
            val rightBrow = contour(FaceContour.RIGHT_EYEBROW_TOP)
            val mouthLeft = landmark(FaceLandmark.MOUTH_LEFT) ?: NormPoint(0.45f, 0.65f)
            val mouthRight = landmark(FaceLandmark.MOUTH_RIGHT) ?: NormPoint(0.55f, 0.65f)
            val mouthBottom = landmark(FaceLandmark.MOUTH_BOTTOM) ?: NormPoint(0.5f, 0.68f)
            val eyeLs = landmark(FaceLandmark.LEFT_EYE) ?: mean(leftEye, NormPoint(0.4f, 0.4f))
            val eyeRs = landmark(FaceLandmark.RIGHT_EYE) ?: mean(rightEye, NormPoint(0.6f, 0.4f))
            val noseBase = landmark(FaceLandmark.NOSE_BASE) ?: NormPoint(0.5f, 0.58f)
            val result = FaceGeometry(
                faceOval = contour(FaceContour.FACE),
                leftEye = leftEye,
                rightEye = rightEye,
                leftBrowTop = leftBrow,
                rightBrowTop = rightBrow,
                leftBrowBottom = contour(FaceContour.LEFT_EYEBROW_BOTTOM),
                rightBrowBottom = contour(FaceContour.RIGHT_EYEBROW_BOTTOM),
                upperLipTop = contour(FaceContour.UPPER_LIP_TOP),
                upperLipBottom = contour(FaceContour.UPPER_LIP_BOTTOM),
                lowerLipTop = contour(FaceContour.LOWER_LIP_TOP),
                lowerLipBottom = contour(FaceContour.LOWER_LIP_BOTTOM),
                noseBridge = contour(FaceContour.NOSE_BRIDGE),
                noseBottom = contour(FaceContour.NOSE_BOTTOM),
                leftCheek = contour(FaceContour.LEFT_CHEEK),
                rightCheek = contour(FaceContour.RIGHT_CHEEK),
                leftEyeCenter = eyeLs,
                rightEyeCenter = eyeRs,
                leftBrowCenter = mean(leftBrow, NormPoint(eyeLs.x, eyeLs.y - 0.06f)),
                rightBrowCenter = mean(rightBrow, NormPoint(eyeRs.x, eyeRs.y - 0.06f)),
                mouthLeft = mouthLeft,
                mouthRight = mouthRight,
                mouthBottom = mouthBottom,
                noseBase = noseBase
            )
            if (result.isValid) result else null
        }.getOrNull()
    }
}
