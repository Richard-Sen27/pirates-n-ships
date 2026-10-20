package com.richardsenger.piratesnships.combat.cannon.client;

import com.richardsenger.piratesnships.combat.cannon.CannonBlock;
import com.richardsenger.piratesnships.combat.cannon.CannonCarriage;
import com.richardsenger.piratesnships.combat.cannon.CannonHandlePayload;
import com.richardsenger.piratesnships.combat.cannon.CannonPart;
import com.richardsenger.piratesnships.platform.Services;
import com.richardsenger.piratesnships.platform.event.ClientEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

/**
 * Client side of handling a carriage gun by hand (CAN5, docs/design.md "Handling the guns by hand"). Pressing use with
 * an empty hand (not sneaking) on a gun's grip ({@link CannonCarriage#grips}) lets vanilla send the block use (the server
 * gives the player hold of the gun) and starts holding; while the button stays down, vanilla's repeated uses are
 * cancelled and every tick the movement input, turned into the world by the player's yaw, goes to the server
 * ({@link CannonHandlePayload}); letting go sends the release. The server moves the gun and ends a hold it refuses.
 */
public final class CannonHandleClient {

    private static boolean holding;

    private CannonHandleClient() {
    }

    public static void init() {
        ClientEvents.INTERACTION_KEY.register(CannonHandleClient::onInteraction);
        ClientEvents.CLIENT_TICK_END.register(CannonHandleClient::onTick);
        ClientEvents.CLIENT_DISCONNECT.register(mc -> holding = false);
    }

    private static ClientEvents.InteractionKeyResult onInteraction(Minecraft mc, ClientEvents.InteractionInput input, InteractionHand hand) {
        if (input != ClientEvents.InteractionInput.USE) return ClientEvents.InteractionKeyResult.PASS;
        if (holding) return ClientEvents.InteractionKeyResult.CANCEL; // held: the gun is in hand, no other use
        if (hand == InteractionHand.MAIN_HAND && mc.player != null && mc.level != null && mc.player.getMainHandItem().isEmpty()
                && !mc.player.isSecondaryUseActive() && mc.hitResult instanceof BlockHitResult hit
                && hit.getType() == HitResult.Type.BLOCK) {
            BlockState state = mc.level.getBlockState(hit.getBlockPos());
            if (state.getBlock() instanceof CannonBlock
                    && CannonCarriage.grips(state.getValue(CannonBlock.PART) == CannonPart.FRONT, state.getValue(CannonBlock.FACING),
                    hit.getDirection())) {
                holding = true;
            }
        }
        return ClientEvents.InteractionKeyResult.PASS;
    }

    private static void onTick(Minecraft mc) {
        if (!holding) return;
        LocalPlayer player = mc.player;
        if (player == null || mc.level == null || mc.getConnection() == null) {
            holding = false;
            return;
        }
        if (!mc.options.keyUse.isDown()) {
            Services.NETWORK.sendToServer(new CannonHandlePayload(0f, 0f, true));
            holding = false;
            return;
        }
        float left = player.input.leftImpulse;
        float forward = player.input.forwardImpulse;
        double yaw = Math.toRadians(player.getYRot());
        double sin = Math.sin(yaw);
        double cos = Math.cos(yaw);
        // as Entity.moveRelative turns the input by the yaw
        float x = (float) (left * cos - forward * sin);
        float z = (float) (forward * cos + left * sin);
        Services.NETWORK.sendToServer(new CannonHandlePayload(x, z, false));
    }
}
