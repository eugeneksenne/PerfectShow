package com.wonderful.ishow.makeup;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PointF;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.Rect;
import androidx.annotation.ColorInt;
import androidx.annotation.IntDef;
import androidx.annotation.NonNull;

import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;

public class Makeup extends BitmapLayer {
	
	// keep in consistent with native side in venus/Makeup.cpp
	public static final int BLUSH_SHAPE_DEFAULT  = 0;
	public static final int BLUSH_SHAPE_DISK     = 1;
	public static final int BLUSH_SHAPE_OVAL     = 2;
	public static final int BLUSH_SHAPE_TRIANGLE = 3;
	public static final int BLUSH_SHAPE_HEART    = 4;
	public static final int BLUSH_SHAPE_SEAGULL  = 5;
	public static final int BLUSH_SHAPE_COUNT    = 6;
	
	@IntDef({
		BLUSH_SHAPE_DEFAULT ,
		BLUSH_SHAPE_DISK    ,
		BLUSH_SHAPE_OVAL    ,
		BLUSH_SHAPE_TRIANGLE,
		BLUSH_SHAPE_HEART   ,
		BLUSH_SHAPE_SEAGULL ,
		BLUSH_SHAPE_COUNT   ,  // internal usage
	})
	@Retention(RetentionPolicy.SOURCE)
	public @interface BlushShape {}
	
	private Feature feature;
	
	public Makeup(Bitmap image, final PointF[] points) {
		super(image);
		
		feature = new Feature(image, points);
	}

	public Bitmap markFeaturePoints() {
		return feature.mark();
	}
	
	public void applyBrow(final Bitmap eyeBrow, @ColorInt int color, float amount) {
		final PointF[] points = feature.getFeaturePoints();
		if(Feature.isNativeAvailable()) {
			nativeApplyBrow(intermediateImage, outputImage, points, eyeBrow, color, amount);
			return;
		}
		Canvas canvas = new Canvas(intermediateImage);
		canvas.drawBitmap(outputImage, 0, 0, null);
		if(eyeBrow == null || amount <= 0f || points.length < 32) return;
		Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
		paint.setColorFilter(new android.graphics.PorterDuffColorFilter(color, PorterDuff.Mode.SRC_IN));
		paint.setAlpha(Math.round(amount * 255f));
		drawRegionOverlay(canvas, eyeBrow, points[22], points[20], paint, false);
		drawRegionOverlay(canvas, eyeBrow, points[26], points[28], paint, true);
	}
	
	public void applyEyeLash(Bitmap mask, int color, float amount) {
		PointF[] points = feature.getFeaturePoints();
		if(Feature.isNativeAvailable()) {
			nativeApplyEyeLash(intermediateImage, outputImage, points, mask, color, amount);
			return;
		}
		Canvas canvas = new Canvas(intermediateImage);
		canvas.drawBitmap(outputImage, 0, 0, null);
		if(mask == null || amount <= 0f || points.length < 52) return;
		Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
		paint.setColorFilter(new android.graphics.PorterDuffColorFilter(color, PorterDuff.Mode.SRC_IN));
		paint.setAlpha(Math.round(amount * 255f));
		drawRegionOverlay(canvas, mask, points[38], points[34], paint, false);
		drawRegionOverlay(canvas, mask, points[44], points[48], paint, true);
	}
	
	// tried to use #LayerDrawable
	private static Bitmap mergeLayers(@NonNull final Bitmap[] layers) {
		if(layers == null || layers.length <= 0)
			return null;
		
		Bitmap bitmap = layers[0].copy(Bitmap.Config.ARGB_8888, true);
		Canvas canvas = new Canvas(bitmap);
		
		// merge down these layers, here I use default blending mode, change mode if necessary.
		for(int i = 1; i < layers.length; ++i)
			canvas.drawBitmap(layers[i], 0, 0, null);
		
		return bitmap;
	}
	
	public void applyEyeShadow(@NonNull final Bitmap[] masks, @NonNull final int[] colors, float amount) {
		PointF[] points = feature.getFeaturePoints();
		
		final int count = masks.length;
		Bitmap[] layers = new Bitmap[count];
		
		for(int i = 0; i < count; ++i)
			layers[i] = Effect.tone(masks[i], colors[i]);

		Bitmap eye_shadow = mergeLayers(layers);
		if(Feature.isNativeAvailable()) {
			nativeApplyEye(intermediateImage, outputImage, points, eye_shadow, amount);
			return;
		}
		Canvas canvas = new Canvas(intermediateImage);
		canvas.drawBitmap(outputImage, 0, 0, null);
		if(eye_shadow == null || amount <= 0f || points.length < 52) return;
		Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
		paint.setAlpha(Math.round(amount * 200f));
		drawRegionOverlay(canvas, eye_shadow, points[38], points[34], paint, false);
		drawRegionOverlay(canvas, eye_shadow, points[44], points[48], paint, true);
	}
	
	public void applyIris(Bitmap iris, float amount) {
		PointF[] points = feature.getFeaturePoints();
		if(Feature.isNativeAvailable()) {
			nativeApplyIris(intermediateImage, outputImage, points, iris, amount);
			return;
		}
		Canvas canvas = new Canvas(intermediateImage);
		canvas.drawBitmap(outputImage, 0, 0, null);
		if(iris == null || amount <= 0f || points.length < 52) return;
		Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
		paint.setAlpha(Math.round(amount * 200f));
		float rR = Math.max(4f, Math.abs(points[38].x - points[34].x) * 0.25f);
		float rL = Math.max(4f, Math.abs(points[48].x - points[44].x) * 0.25f);
		canvas.drawBitmap(iris, null, new android.graphics.RectF(points[42].x - rR, points[42].y - rR, points[42].x + rR, points[42].y + rR), paint);
		canvas.drawBitmap(iris, null, new android.graphics.RectF(points[43].x - rL, points[43].y - rL, points[43].x + rL, points[43].y + rL), paint);
	}
	
	public void applyBlush(@BlushShape int shape, int color, float amount) {
		PointF[] points = feature.getFeaturePoints();
		if(Feature.isNativeAvailable()) {
			nativeApplyBlush(intermediateImage, outputImage, points, shape, color, amount);
			return;
		}
		Canvas canvas = new Canvas(intermediateImage);
		canvas.drawBitmap(outputImage, 0, 0, null);
		if(amount <= 0f || points.length < 63) return;
		float eyeDist = Math.max(20f, Math.abs(points[43].x - points[42].x));
		float radius = eyeDist * 0.35f;
		int baseColor = (color & 0x00FFFFFF) | (Math.round(amount * 110f) << 24);
		int transparentColor = color & 0x00FFFFFF;
		drawBlushSpot(canvas, (points[38].x + points[62].x) * 0.5f, points[62].y + eyeDist * 0.05f, radius, baseColor, transparentColor);
		drawBlushSpot(canvas, (points[48].x + points[58].x) * 0.5f, points[58].y + eyeDist * 0.05f, radius, baseColor, transparentColor);
	}

	private static void drawBlushSpot(Canvas canvas, float cx, float cy, float radius, int centerColor, int edgeColor) {
		Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
		paint.setShader(new android.graphics.RadialGradient(cx, cy, radius, centerColor, edgeColor, android.graphics.Shader.TileMode.CLAMP));
		canvas.drawCircle(cx, cy, radius, paint);
	}

	private static void drawRegionOverlay(Canvas canvas, Bitmap overlay, PointF leftPt, PointF rightPt, Paint paint, boolean flipX) {
		float w = Math.max(8f, Math.abs(rightPt.x - leftPt.x) * 1.25f);
		float h = w * overlay.getHeight() / Math.max(1f, (float) overlay.getWidth());
		float cx = (leftPt.x + rightPt.x) * 0.5f;
		float cy = (leftPt.y + rightPt.y) * 0.5f;
		canvas.save();
		canvas.translate(cx, cy);
		if(flipX) canvas.scale(-1f, 1f);
		android.graphics.RectF dst = new android.graphics.RectF(-w * 0.5f, -h * 0.5f, w * 0.5f, h * 0.5f);
		canvas.drawBitmap(overlay, null, dst, paint);
		canvas.restore();
	}
	
	/**
	 * Lip gloss and lipstick can make your lips look fuller, glossier and better! See how to 
	 * <a href="http://www.wikihow.com/Apply-Lip-Color">apply lip color</a>.
	 * 
	 * @param color color.
	 * @param amount 0 means no change, and 1 means fully applied.
	 */
	public void applyLip(@ColorInt int color, float amount) {
		final PointF position = new PointF();

		Path path = feature.getLipsPath();
		Bitmap mask = Feature.createMask(path, color, 8, position);
		mask = Effect.tone(mask, color, amount);

//		bmp_modified = Effect.tint(intermediateImage, color, t);
		Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
		paint.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.SRC));
		final Rect rect = new Rect(Math.round(position.x), Math.round(position.y), mask.getWidth(), mask.getHeight());
//		canvas.drawColor(Color.TRANSPARENT);
		Canvas canvas = new Canvas(intermediateImage);
		canvas.drawBitmap(outputImage, 0, 0, null);
//		canvas.drawBitmap(intermediateImage, rect, rect, paint);
		paint.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.SRC_OVER));
		canvas.drawBitmap(mask, position.x, position.y, paint);
	}
	
	
	private static native void nativeApplyBrow     (Bitmap dst, Bitmap src, final PointF[] points, Bitmap mask, int color, float amount);
	private static native void nativeApplyEye      (Bitmap dst, Bitmap src, final PointF[] points, Bitmap cosmetic, float amount);
	private static native void nativeApplyEyeLash  (Bitmap dst, Bitmap src, final PointF[] points, Bitmap mask, int color, float amount);
	private static native void nativeApplyEyeShadow(Bitmap dst, Bitmap src, final PointF[] points, Bitmap[] masks, int[] colors, float amount);
	private static native void nativeApplyIris     (Bitmap dst, Bitmap src, final PointF[] points, Bitmap iris, float amount);
	private static native void nativeApplyBlush    (Bitmap dst, Bitmap src, final PointF[] points, int shape, int color, float amount);
	private static native void nativeApplyLip      (Bitmap dst, Bitmap src, final PointF[] points, int color, float amount);
	
}
