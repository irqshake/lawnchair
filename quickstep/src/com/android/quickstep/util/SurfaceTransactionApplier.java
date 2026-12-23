/*
 * Copyright (C) 2020 The Android Open Source Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package com.android.quickstep.util;

import android.annotation.TargetApi;
import android.os.Build;
import android.os.Handler;
import android.os.Message;
import android.view.SurfaceControl;
import android.view.SurfaceControl.Transaction;
import android.view.View;
import android.view.View.OnAttachStateChangeListener;
import android.view.ViewRootImpl;

import com.android.launcher3.Utilities;
import com.android.quickstep.RemoteAnimationTargets.ReleaseCheck;

import java.util.ArrayDeque;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Set;

import app.lawnchair.compat.LawnchairQuickstepCompat;

/**
 * Helper class to apply surface transactions in sync with RenderThread similar to
 *   android.view.SyncRtSurfaceTransactionApplier
 * with some Launcher specific utility methods
 */
@TargetApi(Build.VERSION_CODES.R)
public class SurfaceTransactionApplier extends ReleaseCheck {

    private static final int MSG_UPDATE_SEQUENCE_NUMBER = 0;
    private static final int MAX_TRANSACTION_POOL_SIZE = 4;

    private final Handler mApplyHandler;
    private final ArrayDeque<Transaction> mTransactionPool = new ArrayDeque<>();
    private final Set<Transaction> mAcquiredTransactions =
            Collections.newSetFromMap(new IdentityHashMap<>());

    private boolean mInitialized;
    private SurfaceControl mBarrierSurfaceControl;
    private ViewRootImpl mTargetViewRootImpl;

    private int mLastSequenceNumber = 0;

    /**
     * @param targetView The view in the surface that acts as synchronization anchor.
     */
    public SurfaceTransactionApplier(View targetView) {
        if (targetView.isAttachedToWindow()) {
            initialize(targetView);
        } else {
            mInitialized = false;
            targetView.addOnAttachStateChangeListener(new OnAttachStateChangeListener() {
                @Override
                public void onViewAttachedToWindow(View v) {
                    if (!mInitialized) {
                        targetView.removeOnAttachStateChangeListener(this);
                        initialize(targetView);
                    }
                }

                @Override
                public void onViewDetachedFromWindow(View v) {
                    // Do nothing
                }
            });
        }
        mApplyHandler = new Handler(this::onApplyMessage);
        setCanRelease(true);
    }

    private void initialize(View view) {
        mTargetViewRootImpl = view.getViewRootImpl();
        try {
            mBarrierSurfaceControl = mTargetViewRootImpl.getSurfaceControl();
        } catch (Throwable t) {
            // Ignore
        }
        mInitialized = true;
    }

    protected boolean onApplyMessage(Message msg) {
        if (msg.what == MSG_UPDATE_SEQUENCE_NUMBER) {
            setCanRelease(msg.arg1 == mLastSequenceNumber);
            return true;
        }
        return false;
    }

    /**
     * Obtains a transaction for simple surface property updates (transform, alpha, crop, layer).
     * Pass the returned transaction to {@link #scheduleApply(Transaction)} and do not retain a
     * reference to it afterwards. Once consumed by the applier, it is recycled internally.
     */
    public Transaction obtainTransaction() {
        Transaction transaction;
        synchronized (mTransactionPool) {
            transaction = mTransactionPool.pollFirst();
        }
        if (transaction == null) {
            transaction = new Transaction();
        }
        synchronized (mAcquiredTransactions) {
            mAcquiredTransactions.add(transaction);
        }
        return transaction;
    }

    private boolean isAcquiredTransaction(Transaction transaction) {
        synchronized (mAcquiredTransactions) {
            return mAcquiredTransactions.remove(transaction);
        }
    }

    private void clearAndRecycleTransaction(Transaction transaction) {
        if (Utilities.ATLEAST_S) {
            transaction.clear();
        }
        synchronized (mTransactionPool) {
            if (mTransactionPool.size() < MAX_TRANSACTION_POOL_SIZE) {
                mTransactionPool.offerFirst(transaction);
            }
        }
    }

    /**
     * Schedules applying surface parameters on the next frame.
     *
     * @param params The surface parameters to apply. DO NOT MODIFY the list after passing into
     *               this method to avoid synchronization issues.
     */
    public void scheduleApply(SurfaceTransaction params) {
        scheduleApply(params.getTransaction());
    }

    /**
     * Same as {@link #scheduleApply(SurfaceTransaction)} but accepts the underlying
     * {@link Transaction} directly, avoiding the wrapper allocation on hot animation paths.
     *
     * @param t The transaction to apply. DO NOT MODIFY it after passing it to this method.
     */
    public void scheduleApply(Transaction t) {
        final boolean recycle = isAcquiredTransaction(t);
        if (!mInitialized) {
            t.apply();
            if (recycle) {
                clearAndRecycleTransaction(t);
            }
            return;
        }
        View view = mTargetViewRootImpl.getView();
        if (view == null) {
            // The transaction was not applied, so it cannot safely be reused.
            return;
        }

        mLastSequenceNumber++;
        final int toApplySeqNo = mLastSequenceNumber;
        setCanRelease(false);
        mTargetViewRootImpl.registerRtFrameCallback(frame -> {
            if (mBarrierSurfaceControl == null && !Utilities.ATLEAST_Q) return;
            if (mBarrierSurfaceControl == null || !mBarrierSurfaceControl.isValid()) {
                Message.obtain(mApplyHandler, MSG_UPDATE_SEQUENCE_NUMBER, toApplySeqNo, 0)
                        .sendToTarget();
                return;
            }
            if (LawnchairQuickstepCompat.ATLEAST_S) {
                mTargetViewRootImpl.mergeWithNextTransaction(t, frame);
            } else {
                t.apply();
            }
            if (recycle) {
                clearAndRecycleTransaction(t);
            }
            Message.obtain(mApplyHandler, MSG_UPDATE_SEQUENCE_NUMBER, toApplySeqNo, 0)
                    .sendToTarget();
        });

        // Make sure a frame gets scheduled.
        view.invalidate();
    }
}
