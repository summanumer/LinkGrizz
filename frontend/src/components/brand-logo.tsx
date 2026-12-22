import Image from "next/image";
export function BrandLogo({ compact = false }: { compact?: boolean }) {
  if (compact) return <span className="relative block size-10 overflow-hidden rounded-xl bg-white"><Image src="/brand/linkgrizz-logo.png" alt="LinkGrizz" width={2048} height={683} unoptimized className="absolute top-[-7px] left-[-14px] h-auto w-[164px] max-w-none" /></span>;
  return <Image src="/brand/linkgrizz-logo.png" alt="LinkGrizz" width={2048} height={683} priority unoptimized className="h-auto w-[230px] max-w-full" />;
}
