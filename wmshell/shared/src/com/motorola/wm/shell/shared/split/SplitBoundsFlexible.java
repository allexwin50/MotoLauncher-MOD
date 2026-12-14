/*
 * Motorola Android 17 Flexible Split Bounds Parcelable compatibility layer.
 * Matches com.motorola.wm.shell.shared.split.SplitBoundsFlexible wire format.
 */
package com.motorola.wm.shell.shared.split;

import android.graphics.Rect;
import android.os.Parcel;
import android.os.Parcelable;

import androidx.annotation.NonNull;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public class SplitBoundsFlexible implements Parcelable {
    public int splitAppCount;
    public List<Rect> bounds;
    public List<Rect> visualDividerBounds;
    public List<Float> topTaskPercents;
    public List<Float> leftTaskPercents;
    public boolean appsStackedVertically;
    public List<Integer> taskIds;
    public List<Float> dividerWidthPercents;
    public List<Float> dividerHeightPercents;
    public final int snapPosition;

    public SplitBoundsFlexible(@NonNull Parcel parcel) {
        splitAppCount = parcel.readInt();
        bounds = parcel.createTypedArrayList(Rect.CREATOR);
        if (bounds == null) {
            bounds = new ArrayList<>();
        }
        visualDividerBounds = parcel.createTypedArrayList(Rect.CREATOR);
        if (visualDividerBounds == null) {
            visualDividerBounds = new ArrayList<>();
        }

        int topCount = parcel.readInt();
        topTaskPercents = new ArrayList<>(Math.max(0, topCount));
        for (int i = 0; i < topCount; i++) {
            topTaskPercents.add(parcel.readFloat());
        }

        int leftCount = parcel.readInt();
        leftTaskPercents = new ArrayList<>(Math.max(0, leftCount));
        for (int i = 0; i < leftCount; i++) {
            leftTaskPercents.add(parcel.readFloat());
        }

        appsStackedVertically = parcel.readBoolean();

        int taskCount = parcel.readInt();
        taskIds = new ArrayList<>(Math.max(0, taskCount));
        for (int i = 0; i < taskCount; i++) {
            taskIds.add(parcel.readInt());
        }

        int divWidthCount = parcel.readInt();
        dividerWidthPercents = new ArrayList<>(Math.max(0, divWidthCount));
        for (int i = 0; i < divWidthCount; i++) {
            dividerWidthPercents.add(parcel.readFloat());
        }

        int divHeightCount = parcel.readInt();
        dividerHeightPercents = new ArrayList<>(Math.max(0, divHeightCount));
        for (int i = 0; i < divHeightCount; i++) {
            dividerHeightPercents.add(parcel.readFloat());
        }

        snapPosition = parcel.readInt();
    }

    @Override
    public void writeToParcel(@NonNull Parcel parcel, int flags) {
        parcel.writeInt(splitAppCount);
        parcel.writeTypedList(bounds, flags);
        parcel.writeTypedList(visualDividerBounds, flags);

        parcel.writeInt(topTaskPercents != null ? topTaskPercents.size() : 0);
        if (topTaskPercents != null) {
            for (Float val : topTaskPercents) {
                parcel.writeFloat(val);
            }
        }

        parcel.writeInt(leftTaskPercents != null ? leftTaskPercents.size() : 0);
        if (leftTaskPercents != null) {
            for (Float val : leftTaskPercents) {
                parcel.writeFloat(val);
            }
        }

        parcel.writeBoolean(appsStackedVertically);

        parcel.writeInt(taskIds != null ? taskIds.size() : 0);
        if (taskIds != null) {
            for (Integer id : taskIds) {
                parcel.writeInt(id);
            }
        }

        parcel.writeInt(dividerWidthPercents != null ? dividerWidthPercents.size() : 0);
        if (dividerWidthPercents != null) {
            for (Float val : dividerWidthPercents) {
                parcel.writeFloat(val);
            }
        }

        parcel.writeInt(dividerHeightPercents != null ? dividerHeightPercents.size() : 0);
        if (dividerHeightPercents != null) {
            for (Float val : dividerHeightPercents) {
                parcel.writeFloat(val);
            }
        }

        parcel.writeInt(snapPosition);
    }

    @Override
    public int describeContents() {
        return 0;
    }

    @Override
    public boolean equals(Object obj) {
        if (!(obj instanceof SplitBoundsFlexible)) {
            return false;
        }
        SplitBoundsFlexible other = (SplitBoundsFlexible) obj;
        return splitAppCount == other.splitAppCount
                && appsStackedVertically == other.appsStackedVertically
                && snapPosition == other.snapPosition
                && Objects.equals(bounds, other.bounds)
                && Objects.equals(taskIds, other.taskIds);
    }

    @Override
    public int hashCode() {
        return Objects.hash(splitAppCount, bounds, taskIds, appsStackedVertically, snapPosition);
    }

    @Override
    @NonNull
    public String toString() {
        return "SplitBoundsFlexible{count=" + splitAppCount
                + ", taskIds=" + taskIds
                + ", vertical=" + appsStackedVertically
                + ", snapPosition=" + snapPosition + "}";
    }

    public static final Creator<SplitBoundsFlexible> CREATOR = new Creator<SplitBoundsFlexible>() {
        @Override
        public SplitBoundsFlexible createFromParcel(Parcel in) {
            return new SplitBoundsFlexible(in);
        }

        @Override
        public SplitBoundsFlexible[] newArray(int size) {
            return new SplitBoundsFlexible[size];
        }
    };
}
