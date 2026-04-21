"use client";

import { useState } from "react";
import { format } from "date-fns";
import { vi } from "date-fns/locale";
import * as Popover from "@radix-ui/react-popover";
import { Calendar } from "./calendar";
import { Button } from "./button";
import { cn } from "@/lib/utils";

interface DatePickerProps {
  value?: Date;
  onChange?: (date: Date | undefined) => void;
  placeholder?: string;
  error?: string;
  disabled?: boolean;
}

function DatePicker({
  value,
  onChange,
  placeholder = "Chọn ngày",
  error,
  disabled,
}: DatePickerProps) {
  const [open, setOpen] = useState(false);

  return (
    <div className="w-full">
      <Popover.Root open={open} onOpenChange={setOpen}>
        <Popover.Trigger asChild>
          <Button
            variant="outline"
            disabled={disabled}
            className={cn(
              "w-full justify-start text-left font-normal",
              !value && "text-gray-400",
              error && "border-red-500"
            )}
          >
            <svg className="mr-2 h-4 w-4" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2">
              <rect x="3" y="4" width="18" height="18" rx="2" ry="2" />
              <line x1="16" y1="2" x2="16" y2="6" />
              <line x1="8" y1="2" x2="8" y2="6" />
              <line x1="3" y1="10" x2="21" y2="10" />
            </svg>
            {value ? format(value, "dd/MM/yyyy", { locale: vi }) : placeholder}
          </Button>
        </Popover.Trigger>
        <Popover.Portal>
          <Popover.Content className="z-50 rounded-md border border-gray-200 bg-white p-0 shadow-md" align="start">
            <Calendar
              mode="single"
              selected={value}
              onSelect={(date) => {
                onChange?.(date);
                setOpen(false);
              }}
              initialFocus
            />
          </Popover.Content>
        </Popover.Portal>
      </Popover.Root>
      {error && <p className="mt-1 text-xs text-red-600">{error}</p>}
    </div>
  );
}

export { DatePicker };
export type { DatePickerProps };
