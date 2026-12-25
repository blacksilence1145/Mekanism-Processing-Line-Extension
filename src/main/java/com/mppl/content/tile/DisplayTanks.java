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

    public static class Chemical implements IChemicalTank {
        private final IChemicalTank delegate;

        public Chemical(IChemicalTank delegate) {
            this.delegate = delegate;
        }

        public IChemicalTank getDelegate() {
            return delegate;
        }

        @Override
        public ChemicalStack getStack() {
            return delegate.getStack();
        }

        @Override
        public void setStack(ChemicalStack stack) {
            // 容器同步在客户端通过 IChemicalTank#setStack 回写；它必须落到真实内部罐。
            // 外部自动化仍然只能走 insert/extract（本视图会拒绝），因此不影响只读语义。
            delegate.setStack(stack);
        }

        @Override
        public void setStackUnchecked(ChemicalStack stack) {
            delegate.setStackUnchecked(stack);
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

    /**
     * 仅用于量筒滴管（gauge dropper）在空方向访问内部缓存罐时允许抽出，仍禁止注入。
     * 外部自动化使用带方向的能力视图，那个视图仍是 {@link Chemical}（完全只读）。
     */
    public static final class ChemicalDrainOnly extends Chemical {
        public ChemicalDrainOnly(IChemicalTank delegate) {
            super(delegate);
        }

        @Override
        public ChemicalStack extract(long amount, Action action, AutomationType automationType) {
            return getDelegate().extract(amount, action, automationType);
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
            // 容器同步在客户端通过 IExtendedFluidTank#setStack 回写；外部 fill/drain 仍被拒绝。
            delegate.setStack(stack);
        }

        @Override
        public void setStackUnchecked(FluidStack stack) {
            delegate.setStackUnchecked(stack);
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
