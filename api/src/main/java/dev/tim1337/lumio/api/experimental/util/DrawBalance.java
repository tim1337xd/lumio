package dev.tim1337.lumio.api.experimental.util;

import dev.tim1337.lumio.api.experimental.draw.Draw;
import dev.tim1337.lumio.api.spi.Backend;

import com.mojang.blaze3d.vertex.PoseStack;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.navigation.ScreenRectangle;

import org.joml.Matrix3x2f;
import org.joml.Matrix3x2fStack;

import java.lang.invoke.MethodHandles;
import java.lang.invoke.VarHandle;

/**
 * The state of the drawing before something draws, so that it can be put back when that ends in the middle: the pose, the scissor, the opacity, the
 * zoom, the panel's look and the font. Otherwise the rest of the frame would be drawn moved, cut off or faded. One is made per listener and used
 * again every frame: saving makes nothing.
 */
public final class DrawBalance {
	/** How deep the pose stack is: the class says it nowhere, and after a failure nothing else tells how much to take off. Read as fast as a field. */
	private static final VarHandle DEPTH = depthField();

	private final Matrix3x2f pose = new Matrix3x2f();
	private int depth;
	private ScreenRectangle scissor;
	private final PoseStack.Pose worldPose = new PoseStack.Pose();
	private PoseStack.Pose worldTop;
	private float alpha;
	private float zoom;

	private static VarHandle depthField() {
		try {
			return MethodHandles.privateLookupIn(Matrix3x2fStack.class, MethodHandles.lookup()).findVarHandle(Matrix3x2fStack.class, "curr", int.class);
		} catch (ReflectiveOperationException | RuntimeException e) {
			Logs.warn("The depth of the pose stack cannot be read: a drawing that fails may move the rest of its frame", e);
			return null;
		}
	}

	private static int depth(Matrix3x2fStack stack) {
		return DEPTH == null ? 0 : (int) DEPTH.get(stack);
	}

	/** Before something draws on the HUD or a screen. */
	public void save(GuiGraphicsExtractor graphics) {
		// without a picture (in a unit test) there is nothing to put back
		if (graphics == null) {
			return;
		}
		savePose(graphics.pose());
		scissor = Backend.get().scissor(graphics);
		saveLook();
	}

	/** Before something draws in the world. */
	public void save(PoseStack stack) {
		worldTop = stack.last();
		worldPose.set(worldTop);
		saveLook();
	}

	/** After a drawing that failed: everything as it was. */
	public void restore(GuiGraphicsExtractor graphics) {
		if (graphics == null) {
			return;
		}
		restorePose(graphics.pose());
		// each scissor is an object of its own, so the one from before is found again
		ScreenRectangle now = Backend.get().scissor(graphics);
		while (now != null && now != scissor) {
			graphics.disableScissor();
			now = Backend.get().scissor(graphics);
		}
		restoreLook();
	}

	public void restore(PoseStack stack) {
		// the stack keeps one object per level
		while (stack.last() != worldTop && !stack.isEmpty()) {
			stack.popPose();
		}
		stack.last().set(worldPose);
		restoreLook();
	}

	void savePose(Matrix3x2fStack stack) {
		pose.set(stack);
		depth = depth(stack);
	}

	void restorePose(Matrix3x2fStack stack) {
		while (depth(stack) > depth) {
			stack.popMatrix();
		}
		stack.set(pose);
	}

	private void saveLook() {
		alpha = Draw.alpha();
		zoom = Draw.zoom();
	}

	private void restoreLook() {
		Draw.setAlpha(alpha);
		Draw.setZoom(zoom);
		Backend.get().leaveLook();
	}
}
