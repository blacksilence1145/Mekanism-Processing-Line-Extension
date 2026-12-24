package com.mppl.content.tile;

import mekanism.api.Action;
import mekanism.api.AutomationType;
import mekanism.api.chemical.ChemicalStack;
import mekanism.api.chemical.IChemicalTank;
import mekanism.api.fluid.IExtendedFluidTank;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

/**
 * 只读储罐视图，用于把这些储罐交给 Jade 显示，而不把内部储罐暴露成可抽取/注入的自动化能力。
 */
public final class DisplayTanks {
    private DisplayTanks() {
    }

    public static final class Chemical implements IChemicalTank {
        private final IChemicalTank delegate;

        public Chemical(IChemicalTank delegate) {
            this.delegate = delegate;
        }

        @Override
        public ChemicalStack getStack() {
            return delegate.getStack();
        }

        @Override
        public void setStack(ChemicalStack stack) {
            // 只读视图：Jade 只读取储罐状态。
        }

        @Override
        public void setStackUnchecked(ChemicalStack stack) {
            // 只读视图：Jade 只读取储罐状态。
        }

        @Override
        public long getCapacity() {
            return delegate.getCapacity();
        }

        @Override
        public boolean isValid(ChemicalStack stack) {
            return delegate.isValid(stack);
        }

        @Override
        public ChemicalStack insert(ChemicalStack stack, Action action, AutomationType automationType) {
            return stack;
        }

        @Override
        public ChemicalStack extract(long amount, Action action, AutomationType automationType) {
            return ChemicalStack.EMPTY;
        }

        @Override
        public void onContentsChanged() {
            // 只读视图不参与内容同步。
        }
    }

    public static final class Fluid implements IExtendedFluidTank {
        private final IExtendedFluidTank delegate;

        public Fluid(IExtendedFluidTank delegate) {
            this.delegate = delegate;
        }

        @Override
        public FluidStack getFluid() {
            return delegate.getFluid();
        }

        @Override
        public int getFluidAmount() {
            return delegate.getFluidAmount();
        }

        @Override
        public int getCapacity() {
            return delegate.getCapacity();
        }

        @Override
        public boolean isFluidValid(FluidStack stack) {
            return delegate.isFluidValid(stack);
        }

        @Override
        public void setStack(FluidStack stack) {
            // 只读视图：Jade 只读取储罐状态。
        }

        @Override
        public void setStackUnchecked(FluidStack stack) {
            // 只读视图：Jade 只读取储罐状态。
        }

        @Override
        public FluidStack insert(FluidStack stack, Action action, AutomationType automationType) {
            return stack;
        }

        @Override
        public FluidStack extract(int amount, Action action, AutomationType automationType) {
            return FluidStack.EMPTY;
        }

        @Override
        public int fill(FluidStack resource, IFluidHandler.FluidAction action) {
            return 0;
        }

        @Override
        public FluidStack drain(FluidStack resource, IFluidHandler.FluidAction action) {
            return FluidStack.EMPTY;
        }

        @Override
        public FluidStack drain(int maxDrain, IFluidHandler.FluidAction action) {
            return FluidStack.EMPTY;
        }

        @Override
        public void onContentsChanged() {
            // 只读视图不参与内容同步。
        }
    }
}
